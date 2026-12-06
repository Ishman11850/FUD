package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.remote.FudAttendanceRepository
import com.example.data.security.DeviceSecurityHelper
import com.example.ui.MainViewModel
import com.example.ui.auth.GoogleAuthHelper
import com.example.ui.auth.LandingAndAuthScreen
import com.example.ui.portals.MainPortalShell
import com.example.ui.theme.FudAttendanceTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val systemDark = isSystemInDarkTheme()
            var darkMode by remember { mutableStateOf(systemDark) }
            FudAttendanceTheme(darkTheme = darkMode) {
                FudAppNavigation(
                    darkMode = darkMode,
                    onToggleTheme = { darkMode = !darkMode },
                )
            }
        }
    }
}

@Composable
private fun FudAppNavigation(
    darkMode: Boolean,
    onToggleTheme: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        GoogleAuthHelper.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = { },
            scope = scope,
        )
    }

    val user = currentUser
    if (user == null) {
        LandingAndAuthScreen(
            darkMode = darkMode,
            onToggleTheme = onToggleTheme,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        )
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: MainViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        val repository = FudAttendanceRepository(db, Firebase.auth)
                        MainViewModel(
                            repository = repository,
                            currentUserId = uid,
                            authEmail = user.email.orEmpty(),
                            authDisplayName = user.displayName.orEmpty(),
                            deviceHelper = DeviceSecurityHelper(app),
                        )
                    }
                },
            )
            MainPortalShell(
                viewModel = viewModel,
                darkMode = darkMode,
                onToggleTheme = onToggleTheme,
                onSignOut = {
                    GoogleAuthHelper.signOut(credentialManager, scope) {
                        currentUser = null
                    }
                },
            )
        }
    }
}
