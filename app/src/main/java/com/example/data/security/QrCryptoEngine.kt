package com.example.data.security

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class DynamicQrToken(
    val rawToken: String,
    val tokenHash: String,
    val sessionId: String,
    val epoch: Long,
    val nonce: String,
    val expiresAtEpochSec: Long,
)

data class ParsedQrPayload(
    val sessionId: String,
    val epoch: Long,
    val nonce: String,
    val expiresAtEpochSec: Long,
    val signature: String,
    val rawToken: String,
    val tokenHash: String,
)

object QrCryptoEngine {
    private val secureRandom = SecureRandom()

    fun generateRandomSalt(): String {
        val bytes = ByteArray(24)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun generateDynamicToken(
        sessionId: String,
        sessionSalt: String,
        rotationSeconds: Long,
    ): DynamicQrToken {
        val nowSec = System.currentTimeMillis() / 1000L
        val safeRotation = rotationSeconds.coerceIn(10L, 60L)
        val epoch = nowSec / safeRotation
        val expiresAt = (epoch + 1L) * safeRotation + 3L
        val nonceBytes = ByteArray(10)
        secureRandom.nextBytes(nonceBytes)
        val nonce = nonceBytes.joinToString("") { "%02x".format(it) }

        val json = JSONObject().apply {
            put("sid", sessionId)
            put("ep", epoch)
            put("nc", nonce)
            put("exp", expiresAt)
        }.toString()

        val encodedPayload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(json.toByteArray(StandardCharsets.UTF_8))
        val signature = signPayload(encodedPayload, sessionSalt)
        val rawToken = "FUDQR1.$encodedPayload.$signature"

        return DynamicQrToken(
            rawToken = rawToken,
            tokenHash = sha256Hex(rawToken),
            sessionId = sessionId,
            epoch = epoch,
            nonce = nonce,
            expiresAtEpochSec = expiresAt,
        )
    }

    fun parseToken(rawToken: String): Result<ParsedQrPayload> {
        return try {
            val trimmed = rawToken.trim()
            val parts = trimmed.split(".")
            require(parts.size == 3 && parts[0] == "FUDQR1") {
                "Unrecognized FUD Attendance QR format."
            }
            val decodedJson = String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
            val obj = JSONObject(decodedJson)
            val sid = obj.getString("sid")
            val ep = obj.getLong("ep")
            val nc = obj.getString("nc")
            val exp = obj.getLong("exp")
            Result.success(
                ParsedQrPayload(
                    sessionId = sid,
                    epoch = ep,
                    nonce = nc,
                    expiresAtEpochSec = exp,
                    signature = parts[2],
                    rawToken = trimmed,
                    tokenHash = sha256Hex(trimmed),
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid or corrupted QR attendance token.", e))
        }
    }

    fun verifySignature(rawToken: String, sessionSalt: String): Boolean {
        val parts = rawToken.trim().split(".")
        if (parts.size != 3 || parts[0] != "FUDQR1") return false
        val expected = signPayload(parts[1], sessionSalt)
        return MessageDigest.isEqual(
            expected.toByteArray(StandardCharsets.UTF_8),
            parts[2].toByteArray(StandardCharsets.UTF_8),
        )
    }

    private fun signPayload(encodedPayload: String, sessionSalt: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(sessionSalt.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        val rawSig = mac.doFinal(encodedPayload.toByteArray(StandardCharsets.UTF_8))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(rawSig)
    }

    fun renderQrBitmap(content: String, sizePx: Int = 560): Bitmap {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val darkColor = Color.rgb(0, 59, 27) // FUD Deep Forest Green QR modules
        val lightColor = Color.rgb(248, 245, 237) // Warm Ivory canvas
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bitmap.setPixel(x, y, if (matrix.get(x, y)) darkColor else lightColor)
            }
        }
        return bitmap
    }
}
