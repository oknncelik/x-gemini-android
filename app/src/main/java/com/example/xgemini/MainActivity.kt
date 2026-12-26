package com.example.xgemini

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.lifecycle.ViewModelProvider
import com.example.xgemini.data.GeminiApiClient
import com.example.xgemini.data.SharedPreferencesApiKeyStore
import com.example.xgemini.data.SharedPreferencesAuthSessionStore
import com.example.xgemini.data.XOAuthClient
import com.example.xgemini.ui.XGeminiApp
import com.example.xgemini.ui.theme.XGeminiTheme
import com.example.xgemini.viewmodel.XAppViewModel

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: XAppViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )

        val apiKeyStore = SharedPreferencesApiKeyStore(applicationContext)
        val authSessionStore = SharedPreferencesAuthSessionStore(applicationContext)
        val geminiRepository = GeminiApiClient(apiKeyStore)
        val xAuthRepository = XOAuthClient()

        viewModel = ViewModelProvider(
            this,
            XAppViewModel.provideFactory(
                repository = geminiRepository,
                apiKeyProvider = apiKeyStore,
                authSessionProvider = authSessionStore,
                xAuthRepository = xAuthRepository
            )
        )[XAppViewModel::class.java]

        handleOAuthCallbackIntent(intent)

        setContent {
            XGeminiTheme {
                XGeminiApp(
                    viewModel = viewModel,
                    onOpenExternalUrl = ::openExternalUrl
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthCallbackIntent(intent)
    }

    private fun handleOAuthCallbackIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "xgemini" && data.host == "auth" && data.path == "/x/callback") {
            val encodedQuery = data.encodedQuery
            intent.data = null
            viewModel.handleXOAuthCallbackQuery(encodedQuery)
        }
    }

    private fun openExternalUrl(url: String) {
        val uri = Uri.parse(url)
        val launched = runCatching {
            val colorParams = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(Color.BLACK)
                .build()
            CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(colorParams)
                .build()
                .launchUrl(this, uri)
        }.isSuccess

        if (!launched) {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, uri))
            }
        }
    }
}
