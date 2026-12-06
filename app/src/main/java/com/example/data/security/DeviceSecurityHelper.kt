package com.example.data.security

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.BuildConfig
import com.example.data.model.BleConfidence
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.nio.ByteBuffer
import java.util.UUID
import kotlin.coroutines.resume

data class BleScanOutcome(
    val detected: Boolean,
    val rssi: Int,
    val confidence: BleConfidence,
    val diagnosticNote: String,
)

class DeviceSecurityHelper(private val context: Context) {
    private val appContext = context.applicationContext

    @SuppressLint("HardwareIds")
    fun computeDeviceFingerprintHash(): String {
        val androidId = Settings.Secure.getString(
            appContext.contentResolver,
            Settings.Secure.ANDROID_ID,
        ) ?: "unknown-android-id"
        val raw = listOf(
            androidId,
            Build.MANUFACTURER,
            Build.MODEL,
            Build.BRAND,
            Build.SUPPORTED_ABIS.joinToString(","),
        ).joinToString("|")
        return QrCryptoEngine.sha256Hex(raw)
    }

    fun deviceLabel(): String = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

    fun isBiometricAvailable(): Boolean {
        val manager = BiometricManager.from(appContext)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL,
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticateDevice(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!isBiometricAvailable()) {
            onError("No biometric or device lock credential is enrolled on this device.")
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errString.toString())
                }

                override fun onAuthenticationFailed() {
                    onError("Device biometric check did not match.")
                }
            },
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
            .build()
        prompt.authenticate(promptInfo)
    }

    fun hasBleScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.BLUETOOTH_SCAN,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun scanForClassroomBeacon(
        expectedUuid: String,
        expectedMajor: Int,
        expectedMinor: Int,
        expectedRssiMin: Int,
        devSimulationEnabled: Boolean,
    ): BleScanOutcome {
        // Safety Simulation Mode is strictly restricted to DEBUG builds when hardware is absent
        if (devSimulationEnabled && BuildConfig.DEBUG) {
            return BleScanOutcome(
                detected = true,
                rssi = -61,
                confidence = BleConfidence.SIMULATED_DEV,
                diagnosticNote = "Safety Simulation Mode (Debug): Simulated FUD classroom beacon $expectedMajor:$expectedMinor.",
            )
        }

        if (!hasBleScanPermission()) {
            return BleScanOutcome(
                detected = false,
                rssi = -120,
                confidence = BleConfidence.NONE,
                diagnosticNote = "Bluetooth scan permission not granted.",
            )
        }

        val btManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        val scanner = adapter?.bluetoothLeScanner
        if (adapter == null || !adapter.isEnabled || scanner == null) {
            return BleScanOutcome(
                detected = false,
                rssi = -120,
                confidence = BleConfidence.NONE,
                diagnosticNote = "Bluetooth hardware is disabled or unavailable on this device.",
            )
        }

        val matchedRssi = withTimeoutOrNull(3500L) {
            suspendCancellableCoroutine<Int?> { cont ->
                val callback = object : ScanCallback() {
                    override fun onScanResult(callbackType: Int, result: ScanResult) {
                        val parsed = parseIBeacon(result.scanRecord?.getManufacturerSpecificData(0x004C))
                        if (parsed != null &&
                            parsed.first.equals(expectedUuid, ignoreCase = true) &&
                            parsed.second == expectedMajor &&
                            parsed.third == expectedMinor
                        ) {
                            scanner.stopScan(this)
                            if (cont.isActive) cont.resume(result.rssi)
                        }
                    }

                    override fun onScanFailed(errorCode: Int) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
                val settings = ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .build()
                scanner.startScan(null, settings, callback)
                cont.invokeOnCancellation { scanner.stopScan(callback) }
            }
        }

        return if (matchedRssi != null && matchedRssi >= expectedRssiMin) {
            val confidence = if (matchedRssi >= -72) BleConfidence.HIGH else BleConfidence.MODERATE
            BleScanOutcome(
                detected = true,
                rssi = matchedRssi,
                confidence = confidence,
                diagnosticNote = "Classroom BLE beacon detected ($matchedRssi dBm).",
            )
        } else if (matchedRssi != null) {
            BleScanOutcome(
                detected = false,
                rssi = matchedRssi,
                confidence = BleConfidence.NONE,
                diagnosticNote = "Beacon RSSI ($matchedRssi dBm) weaker than classroom threshold ($expectedRssiMin dBm).",
            )
        } else {
            BleScanOutcome(
                detected = false,
                rssi = -120,
                confidence = BleConfidence.NONE,
                diagnosticNote = "Approved classroom BLE beacon not detected in range.",
            )
        }
    }

    private fun parseIBeacon(manufacturerData: ByteArray?): Triple<String, Int, Int>? {
        if (manufacturerData == null || manufacturerData.size < 23) return null
        if (manufacturerData[0] != 0x02.toByte() || manufacturerData[1] != 0x15.toByte()) return null
        val bb = ByteBuffer.wrap(manufacturerData, 2, 16)
        val uuid = UUID(bb.long, bb.long).toString()
        val major = ((manufacturerData[18].toInt() and 0xFF) shl 8) or (manufacturerData[19].toInt() and 0xFF)
        val minor = ((manufacturerData[20].toInt() and 0xFF) shl 8) or (manufacturerData[21].toInt() and 0xFF)
        return Triple(uuid, major, minor)
    }
}
