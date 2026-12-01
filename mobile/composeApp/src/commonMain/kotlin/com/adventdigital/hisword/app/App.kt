package com.adventdigital.hisword.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.transitions.SlideTransition
import com.russhwolf.settings.Settings
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.screens.splash.SplashScreen
import com.adventdigital.hisword.ui.theme.AndroidBibleTheme
import com.adventdigital.hisword.ui.theme.AppThemeState
import com.adventdigital.hisword.util.Ari
import com.adventdigital.hisword.util.DeepLink
import com.adventdigital.hisword.util.DeepLinkHandler
import org.koin.mp.KoinPlatform

@Composable
fun App() {
    val themeMode by AppThemeState.themeMode.collectAsState()

    LaunchedEffect(Unit) {
        runCatching {
            val settings = KoinPlatform.getKoin().get<Settings>()
            AppThemeState.load(settings)
        }
    }

    AndroidBibleTheme(themeMode = themeMode) {
        Navigator(SplashScreen()) { navigator ->
            LaunchedEffect(Unit) {
                DeepLinkHandler.deepLinks.collect { uri ->
                    val ref = DeepLink.parse(uri) ?: return@collect
                    val ari = Ari.encode(ref.bookId, ref.chapter, ref.verse)
                    navigator.push(BibleReaderScreen(initialAri = ari))
                }
            }

            SlideTransition(navigator)
        }
    }
}
