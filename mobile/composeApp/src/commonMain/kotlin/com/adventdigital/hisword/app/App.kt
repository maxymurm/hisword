package com.adventdigital.hisword.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.transitions.SlideTransition
import com.russhwolf.settings.Settings
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.screens.markers.BookmarksScreen
import com.adventdigital.hisword.ui.screens.readingplan.ReadingPlanScreen
import com.adventdigital.hisword.ui.screens.search.EngineSearchScreen
import com.adventdigital.hisword.ui.screens.splash.SplashScreen
import com.adventdigital.hisword.ui.screens.study.WordStudyScreen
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
                    when (val target = DeepLink.parseTarget(uri)) {
                        is DeepLink.DeepLinkTarget.Passage -> {
                            val ari = Ari.encode(target.ref.bookId, target.ref.chapter, target.ref.verse)
                            navigator.push(BibleReaderScreen(initialAri = ari))
                        }
                        is DeepLink.DeepLinkTarget.Bookmarks -> navigator.push(BookmarksScreen())
                        is DeepLink.DeepLinkTarget.ReadingPlans -> navigator.push(ReadingPlanScreen())
                        is DeepLink.DeepLinkTarget.Search -> navigator.push(EngineSearchScreen())
                        is DeepLink.DeepLinkTarget.WordStudy -> navigator.push(WordStudyScreen(initialStrongsNumber = target.strongsNumber))
                        null -> Unit
                    }
                }
            }

            SlideTransition(navigator)
        }
    }
}
