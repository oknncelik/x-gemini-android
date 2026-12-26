package com.example.xgemini

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.xgemini.data.GeminiApiClient
import com.example.xgemini.data.SharedPreferencesApiKeyStore
import com.example.xgemini.ui.XGeminiApp
import com.example.xgemini.ui.theme.XGeminiTheme
import com.example.xgemini.viewmodel.XAppViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )

        val apiKeyStore = SharedPreferencesApiKeyStore(applicationContext)
        val repository = GeminiApiClient(apiKeyStore)
        val viewModel = ViewModelProvider(
            this,
            XAppViewModel.provideFactory(repository, apiKeyStore)
        )[XAppViewModel::class.java]

        setContent {
            XGeminiTheme {
                XGeminiApp(viewModel = viewModel)
            }
        }
    }
}
