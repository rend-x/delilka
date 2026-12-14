package com.example.delilka

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import com.example.delilka.data.remote.SessionStore
import com.example.delilka.navigation.AppNavigationHost
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val sessionStore: SessionStore by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val hasSavedSession = sessionStore.getSession() != null

        setContent {
            MaterialTheme {
                AppNavigationHost(
                    isAuthenticated = hasSavedSession,
                    onExitApp = { finish() }
                )
            }
        }
    }
}