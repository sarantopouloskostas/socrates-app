package com.socrates.focus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.socrates.focus.service.FocusNotifications
import com.socrates.focus.ui.SocratesApp
import com.socrates.focus.ui.SocratesTheme

class MainActivity : ComponentActivity() {
    private val model: FocusViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            val state by model.ui.collectAsStateWithLifecycle()
            val darkTheme = state.profile?.darkMode ?: isSystemInDarkTheme()
            LaunchedEffect(darkTheme) {
                if (darkTheme) {
                    val night = 0xff0b1320.toInt()
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(night),
                        navigationBarStyle = SystemBarStyle.dark(night)
                    )
                } else {
                    val cream = 0xfff7f4ed.toInt()
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(cream, cream),
                        navigationBarStyle = SystemBarStyle.light(cream, cream)
                    )
                }
            }
            SocratesTheme(darkTheme = darkTheme) { SocratesApp(state, model) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val target = intent?.getStringExtra(FocusNotifications.EXTRA_OPEN_PAGE) ?: return
        runCatching { Page.valueOf(target) }.getOrNull()?.let { model.navigate(it) }
        intent.removeExtra(FocusNotifications.EXTRA_OPEN_PAGE)
    }
}
