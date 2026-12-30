package io.github.clientelitle.glowplayer.auth.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.clientelitle.glowplayer.auth.login.GoogleLoginActivity
import io.github.clientelitle.glowplayer.auth.session.SessionState
import io.github.clientelitle.glowplayer.data.local.AppFontPreferences
import io.github.clientelitle.glowplayer.data.local.LocalDataManager
import io.github.clientelitle.glowplayer.ui.startup.GlowPlayerTheme
import io.github.clientelitle.glowplayer.ui.startup.themeSettings
import javax.inject.Inject

@AndroidEntryPoint
class YouTubeAccountActivity : ComponentActivity() {
    @Inject lateinit var appFontPreferences: AppFontPreferences

    private val viewModel: YouTubeAccountViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdgeLikeMain()
        val theme = LocalDataManager(applicationContext).themeSettings(appFontPreferences)
        setContent {
            val settings = theme.collectAsState(initial = null).value ?: return@setContent
            GlowPlayerTheme(settings) {
                AccountWindow {
                    val state = viewModel.state.collectAsStateWithLifecycle().value
                    LaunchedEffect(state) { if (state == SessionState.SignedOut) finish() }
                    YouTubeAccountScreen(
                        viewModel = viewModel,
                        state = state,
                        onBack = ::finish,
                        onSignInAgain = {
                            startActivity(Intent(this, GoogleLoginActivity::class.java))
                            finish()
                        },
                    )
                }
            }
        }
    }
}
