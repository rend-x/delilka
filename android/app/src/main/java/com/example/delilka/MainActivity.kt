package com.example.delilka

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.delilka.navigation.AppNavigationHost
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AppNavigationHost(
                isAuthenticated = false, // позже будем брать из хранилища токенов
                onExitApp = { finish() }
            )
        }
    }
}

