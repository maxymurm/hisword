package com.adventdigital.hisword.ui.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment as GlanceAlignment
import androidx.glance.layout.Column as GlanceColumn
import androidx.glance.layout.Row as GlanceRow
import androidx.glance.layout.Spacer as GlanceSpacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.Text as GlanceText
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.adventdigital.hisword.MainActivity
import com.adventdigital.hisword.data.remote.VerseOfTheDay
import com.adventdigital.hisword.data.repository.SwordBibleReader
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.util.Ari
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import java.util.Calendar
import java.util.concurrent.TimeUnit

private const val VOTD_PREFS_NAME = "hisword_votd_widget"
private const val KEY_TEXT = "votd_text"
private const val KEY_REFERENCE = "votd_reference"
private const val KEY_ARI = "votd_ari"
private const val KEY_VERSION = "votd_version"
private const val KEY_POOL_INDEX = "votd_pool_index"
private const val KEY_CFG_VERSION = "widget_version_key"
private const val KEY_CFG_BG_ALPHA = "widget_bg_alpha"
private const val KEY_CFG_DARK_TEXT = "widget_dark_text"
private const val KEY_CFG_FONT_SIZE = "widget_font_size"
private const val KEY_CFG_SHOW_ICON = "widget_show_icon"
private const val WORK_NAME_VOTD = "hisword_votd_daily_refresh"

data class WidgetVisualConfig(
    val versionKey: String = "KJV",
    val bgAlphaPercent: Int = 92,
    val darkText: Boolean = true,
    val fontSizeSp: Int = 14,
    val showHeaderBadge: Boolean = true,
)

/**
 * Curated offline Verse of the Day pool used by [VotdRefreshWorker] and Prev/Next
 * widget navigation buttons when offline.
 */
internal val OfflineVotdPool: List<VerseOfTheDay> = listOf(
    VerseOfTheDay(Ari.encode(43, 3, 16), "For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have everlasting life.", "John 3:16", "KJV"),
    VerseOfTheDay(Ari.encode(19, 23, 1), "The LORD is my shepherd; I shall not want.", "Psalm 23:1", "KJV"),
    VerseOfTheDay(Ari.encode(20, 3, 5), "Trust in the LORD with all thine heart; and lean not unto thine own understanding.", "Proverbs 3:5", "KJV"),
    VerseOfTheDay(Ari.encode(45, 8, 28), "And we know that all things work together for good to them that love God, to them who are the called according to his purpose.", "Romans 8:28", "KJV"),
    VerseOfTheDay(Ari.encode(50, 4, 13), "I can do all things through Christ which strengtheneth me.", "Philippians 4:13", "KJV"),
    VerseOfTheDay(Ari.encode(23, 41, 10), "Fear thou not; for I am with thee: be not dismayed; for I am thy God: I will strengthen thee; yea, I will help thee.", "Isaiah 41:10", "KJV"),
    VerseOfTheDay(Ari.encode(19, 119, 105), "Thy word is a lamp unto my feet, and a light unto my path.", "Psalm 119:105", "KJV"),
    VerseOfTheDay(Ari.encode(40, 11, 28), "Come unto me, all ye that labour and are heavy laden, and I will give you rest.", "Matthew 11:28", "KJV"),
    VerseOfTheDay(Ari.encode(6, 1, 9), "Have not I commanded thee? Be strong and of a good courage; be not afraid, neither be thou dismayed: for the LORD thy God is with thee whithersoever thou goest.", "Joshua 1:9", "KJV"),
    VerseOfTheDay(Ari.encode(24, 29, 11), "For I know the thoughts that I think toward you, saith the LORD, thoughts of peace, and not of evil, to give you an expected end.", "Jeremiah 29:11", "KJV"),
)

internal fun dailyFallbackVotd(): VerseOfTheDay {
    val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    return OfflineVotdPool[dayOfYear % OfflineVotdPool.size]
}

actual class VotdWidgetManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    actual fun updateWidget(votd: VerseOfTheDay) {
        persistVotd(context, votd)
        scope.launch {
            try {
                VotdGlanceWidget().updateAll(context)
            } catch (e: Exception) {
                Napier.w("Failed to update VOTD Glance widget: ${e.message}", tag = "VotdWidget")
            }
        }
    }

    actual fun isWidgetSupported(): Boolean = true

    fun scheduleDailyRefresh() {
        val prefs = context.getSharedPreferences(VOTD_PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_TEXT, null).isNullOrBlank()) {
            persistVotd(context, dailyFallbackVotd())
        }
        val request = PeriodicWorkRequestBuilder<VotdRefreshWorker>(24, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME_VOTD,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    companion object {
        internal fun persistVotd(context: Context, votd: VerseOfTheDay) {
            context.getSharedPreferences(VOTD_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_TEXT, votd.text)
                .putString(KEY_REFERENCE, votd.reference)
                .putInt(KEY_ARI, votd.ari)
                .putString(KEY_VERSION, votd.versionName)
                .apply()
        }

        internal fun readConfig(context: Context): WidgetVisualConfig {
            val prefs = context.getSharedPreferences(VOTD_PREFS_NAME, Context.MODE_PRIVATE)
            return WidgetVisualConfig(
                versionKey = prefs.getString(KEY_CFG_VERSION, "KJV") ?: "KJV",
                bgAlphaPercent = prefs.getInt(KEY_CFG_BG_ALPHA, 92).coerceIn(0, 100),
                darkText = prefs.getBoolean(KEY_CFG_DARK_TEXT, true),
                fontSizeSp = prefs.getInt(KEY_CFG_FONT_SIZE, 14).coerceIn(11, 22),
                showHeaderBadge = prefs.getBoolean(KEY_CFG_SHOW_ICON, true),
            )
        }

        internal fun saveConfig(context: Context, config: WidgetVisualConfig) {
            context.getSharedPreferences(VOTD_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CFG_VERSION, config.versionKey)
                .putInt(KEY_CFG_BG_ALPHA, config.bgAlphaPercent.coerceIn(0, 100))
                .putBoolean(KEY_CFG_DARK_TEXT, config.darkText)
                .putInt(KEY_CFG_FONT_SIZE, config.fontSizeSp.coerceIn(11, 22))
                .putBoolean(KEY_CFG_SHOW_ICON, config.showHeaderBadge)
                .apply()
        }

        internal fun stepPoolVerse(context: Context, delta: Int) {
            val prefs = context.getSharedPreferences(VOTD_PREFS_NAME, Context.MODE_PRIVATE)
            val defaultIdx = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % OfflineVotdPool.size
            val currentIdx = prefs.getInt(KEY_POOL_INDEX, defaultIdx)
            val nextIdx = Math.floorMod(currentIdx + delta, OfflineVotdPool.size)
            val nextVotd = OfflineVotdPool[nextIdx]
            prefs.edit().putInt(KEY_POOL_INDEX, nextIdx).apply()
            persistVotd(context, nextVotd)
        }

        internal fun readVotd(context: Context): VerseOfTheDay {
            val prefs = context.getSharedPreferences(VOTD_PREFS_NAME, Context.MODE_PRIVATE)
            val cfg = readConfig(context)
            val storedText = prefs.getString(KEY_TEXT, null)
            val storedRef = prefs.getString(KEY_REFERENCE, null)
            val base = if (storedText.isNullOrBlank() || storedRef.isNullOrBlank()) {
                dailyFallbackVotd()
            } else {
                VerseOfTheDay(
                    ari = prefs.getInt(KEY_ARI, Ari.encode(43, 3, 16)),
                    text = storedText,
                    reference = storedRef,
                    versionName = prefs.getString(KEY_VERSION, cfg.versionKey) ?: cfg.versionKey,
                )
            }

            // Try resolving verse text from configured local SWORD module if Koin is running
            val swordManager = runCatching { GlobalContext.getOrNull()?.get<SwordManager>() }.getOrNull()
            if (swordManager != null && cfg.versionKey.isNotBlank()) {
                val bookId = Ari.decodeBook(base.ari)
                val chapter = Ari.decodeChapter(base.ari)
                val verse = Ari.decodeVerse(base.ari)
                val osis = SwordBibleReader.bookDefForId(bookId)?.osisId
                if (osis != null) {
                    val liveText = runCatching {
                        swordManager.readVerse(cfg.versionKey, osis, chapter, verse, stripMarkup = true)
                    }.getOrNull()
                    if (!liveText.isNullOrBlank()) {
                        return base.copy(text = liveText, versionName = cfg.versionKey.uppercase())
                    }
                }
            }
            return base
        }
    }
}

class VotdPrevAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        VotdWidgetManager.stepPoolVerse(context, -1)
        VotdGlanceWidget().updateAll(context)
    }
}

class VotdNextAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        VotdWidgetManager.stepPoolVerse(context, +1)
        VotdGlanceWidget().updateAll(context)
    }
}

class VotdGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val votd = VotdWidgetManager.readVotd(context)
        val cfg = VotdWidgetManager.readConfig(context)
        val bookId = Ari.decodeBook(votd.ari).coerceAtLeast(1)
        val chapter = Ari.decodeChapter(votd.ari).coerceAtLeast(1)
        val verse = Ari.decodeVerse(votd.ari).coerceAtLeast(1)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("hisword://verse/$bookId/$chapter/$verse")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val alpha = cfg.bgAlphaPercent / 100f
        val bgColor = if (cfg.darkText) Color(0xFFFAFAFC).copy(alpha = alpha) else Color(0xFF14161F).copy(alpha = alpha)
        val fgColor = if (cfg.darkText) Color(0xFF1A1C23) else Color(0xFFF3F4F8)
        val accentColor = if (cfg.darkText) Color(0xFF4338CA) else Color(0xFFA5B4FC)

        provideContent {
            GlanceTheme {
                GlanceColumn(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(16.dp)
                        .background(ColorProvider(bgColor))
                        .padding(14.dp),
                    verticalAlignment = GlanceAlignment.CenterVertically,
                ) {
                    if (cfg.showHeaderBadge) {
                        GlanceRow(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = GlanceAlignment.CenterVertically,
                        ) {
                            GlanceText(
                                text = "HISWORD · VERSE OF THE DAY",
                                style = TextStyle(
                                    color = ColorProvider(accentColor),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            GlanceSpacer(modifier = GlanceModifier.defaultWeight())
                            GlanceText(
                                text = votd.versionName,
                                style = TextStyle(
                                    color = ColorProvider(fgColor.copy(alpha = 0.75f)),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                            )
                        }
                        GlanceSpacer(modifier = GlanceModifier.height(6.dp))
                    }

                    GlanceText(
                        text = "\u201C${votd.text}\u201D",
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(actionStartActivity(openIntent)),
                        style = TextStyle(
                            color = ColorProvider(fgColor),
                            fontSize = cfg.fontSizeSp.sp,
                            fontStyle = FontStyle.Italic,
                        ),
                        maxLines = 4,
                    )

                    GlanceSpacer(modifier = GlanceModifier.height(8.dp))

                    GlanceRow(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = GlanceAlignment.CenterVertically,
                    ) {
                        GlanceText(
                            text = "\u2014 ${votd.reference}",
                            modifier = GlanceModifier.clickable(actionStartActivity(openIntent)),
                            style = TextStyle(
                                color = ColorProvider(accentColor),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        GlanceSpacer(modifier = GlanceModifier.defaultWeight())
                        GlanceText(
                            text = "\u25C0",
                            modifier = GlanceModifier
                                .clickable(actionRunCallback<VotdPrevAction>())
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            style = TextStyle(
                                color = ColorProvider(accentColor),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        GlanceSpacer(modifier = GlanceModifier.width(4.dp))
                        GlanceText(
                            text = "\u25B6",
                            modifier = GlanceModifier
                                .clickable(actionRunCallback<VotdNextAction>())
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            style = TextStyle(
                                color = ColorProvider(accentColor),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }
        }
    }
}

class VotdWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = VotdGlanceWidget()
}

/**
 * Widget configuration Activity (AB.13) allowing users to customize Bible version,
 * background transparency, text polarity, font size, and header icon before adding
 * or reconfiguring the Home Screen widget.
 */
class VotdWidgetConfigActivity : ComponentActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(RESULT_CANCELED)

        val initialConfig = VotdWidgetManager.readConfig(this)
        val availableModules = runCatching {
            GlobalContext.getOrNull()?.get<SwordManager>()?.getBibleModules()?.keys?.map { it.uppercase() }
        }.getOrNull().orEmpty().ifEmpty { listOf("KJV") }

        setContent {
            MaterialTheme {
                var versionKey by remember { mutableStateOf(initialConfig.versionKey) }
                var bgAlpha by remember { mutableStateOf(initialConfig.bgAlphaPercent.toFloat()) }
                var darkText by remember { mutableStateOf(initialConfig.darkText) }
                var fontSize by remember { mutableStateOf(initialConfig.fontSizeSp.toFloat()) }
                var showHeader by remember { mutableStateOf(initialConfig.showHeaderBadge) }

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text("Configure Verse Widget") },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                        )
                    },
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .padding(padding)
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text("Bible Translation", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(availableModules) { mod ->
                                FilterChip(
                                    selected = versionKey.equals(mod, ignoreCase = true),
                                    onClick = { versionKey = mod },
                                    label = { Text(mod) },
                                )
                            }
                        }

                        Column {
                            Text("Background Opacity (${bgAlpha.toInt()}%)", style = MaterialTheme.typography.bodyMedium)
                            Slider(
                                value = bgAlpha,
                                onValueChange = { bgAlpha = it },
                                valueRange = 0f..100f,
                            )
                        }

                        Column {
                            Text("Font Size (${fontSize.toInt()}sp)", style = MaterialTheme.typography.bodyMedium)
                            Slider(
                                value = fontSize,
                                onValueChange = { fontSize = it },
                                valueRange = 11f..22f,
                                steps = 10,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Dark Text on Light Surface")
                            Switch(checked = darkText, onCheckedChange = { darkText = it })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Show Widget Header Badge")
                            Switch(checked = showHeader, onCheckedChange = { showHeader = it })
                        }

                        Spacer(Modifier.weight(1f))

                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val updated = WidgetVisualConfig(
                                    versionKey = versionKey,
                                    bgAlphaPercent = bgAlpha.toInt(),
                                    darkText = darkText,
                                    fontSizeSp = fontSize.toInt(),
                                    showHeaderBadge = showHeader,
                                )
                                VotdWidgetManager.saveConfig(this@VotdWidgetConfigActivity, updated)
                                scope.launch {
                                    runCatching { VotdGlanceWidget().updateAll(this@VotdWidgetConfigActivity) }
                                }
                                val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                setResult(RESULT_OK, resultIntent)
                                finish()
                            },
                        ) {
                            Text("Save Widget Settings")
                        }
                    }
                }
            }
        }
    }
}

class VotdRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val votd = dailyFallbackVotd()
            VotdWidgetManager.persistVotd(applicationContext, votd)
            VotdGlanceWidget().updateAll(applicationContext)
            Result.success()
        } catch (e: Exception) {
            Napier.w("VotdRefreshWorker failed: ${e.message}", tag = "VotdWidget")
            Result.retry()
        }
    }
}
