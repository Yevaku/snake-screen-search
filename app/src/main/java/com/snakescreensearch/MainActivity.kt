package com.snakescreensearch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.core.view.WindowCompat
import com.snakescreensearch.overlay.OverlayService
import com.snakescreensearch.prefs.SssPreferences
import com.snakescreensearch.ui.LocalAppStrings
import com.snakescreensearch.ui.OnboardingScreen
import com.snakescreensearch.ui.rememberAppStrings
import com.snakescreensearch.ui.SettingsRoot
import com.snakescreensearch.ui.theme.SssTheme
import com.snakescreensearch.ui.theme.ThemeMode
import com.snakescreensearch.ui.theme.rememberReducedMotion

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        OverlayService.setSelfUiVisible(this, true)
    }

    override fun onPause() {
        OverlayService.setSelfUiVisible(this, false)
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val context = LocalContext.current
            val prefs = remember { SssPreferences(context) }
            var themeMode by remember { mutableStateOf(prefs.themeMode) }
            var appLanguage by remember { mutableStateOf(prefs.appLanguage) }
            val appStrings = rememberAppStrings(appLanguage)
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
            SssTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(LocalAppStrings provides appStrings) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        SssApp(
                            prefs = prefs,
                            themeMode = themeMode,
                            appLanguage = appLanguage,
                            onThemeModeChange = {
                                themeMode = it
                                prefs.themeMode = it
                            },
                            onAppLanguageChange = {
                                appLanguage = it
                                prefs.appLanguage = it
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SssApp(
    prefs: SssPreferences,
    themeMode: ThemeMode,
    appLanguage: String,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAppLanguageChange: (String) -> Unit,
) {
    var onboardingDone by remember { mutableStateOf(prefs.onboardingDone) }
    val reducedMotion = rememberReducedMotion()
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    AnimatedContent(
        targetState = onboardingDone,
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val forward = targetState
                (slideInHorizontally(spatialSpec) { if (forward) it / 5 else -it / 5 } +
                    fadeIn(effectsSpec))
                    .togetherWith(
                        slideOutHorizontally(spatialSpec) {
                            if (forward) -it / 5 else it / 5
                        } + fadeOut(effectsSpec),
                    )
            }
        },
        label = "root_screen",
    ) { done ->
        if (!done) {
            OnboardingScreen(
                prefs = prefs,
                onFinish = {
                    prefs.lastVersionCode = BuildConfig.VERSION_CODE
                    prefs.onboardingDone = true
                    onboardingDone = true
                },
            )
        } else {
            SettingsRoot(
                prefs = prefs,
                themeMode = themeMode,
                appLanguage = appLanguage,
                onThemeModeChange = onThemeModeChange,
                onAppLanguageChange = onAppLanguageChange,
                onReplayOnboarding = {
                    prefs.onboardingDone = false
                    onboardingDone = false
                },
            )
        }
    }
}
