package com.adventdigital.hisword.ui.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.adventdigital.hisword.MainActivity
import com.adventdigital.hisword.data.remote.VerseOfTheDay
import com.adventdigital.hisword.util.Ari
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit

private const val VOTD_PREFS_NAME = "hisword_votd_widget"
private const val KEY_TEXT = "votd_text"
private const val KEY_REFERENCE = "votd_reference"
private const val KEY_ARI = "votd_ari"
private const val KEY_VERSION = "votd_version"
private const val WORK_NAME_VOTD = "hisword_votd_daily_refresh"

/**
 * Curated offline Verse of the Day pool used by [VotdRefreshWorker] when no
 * network update has occurred yet.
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

        internal fun readVotd(context: Context): VerseOfTheDay {
            val prefs = context.getSharedPreferences(VOTD_PREFS_NAME, Context.MODE_PRIVATE)
            val text = prefs.getString(KEY_TEXT, null)
            val reference = prefs.getString(KEY_REFERENCE, null)
            if (text.isNullOrBlank() || reference.isNullOrBlank()) {
                return dailyFallbackVotd()
            }
            return VerseOfTheDay(
                ari = prefs.getInt(KEY_ARI, Ari.encode(43, 3, 16)),
                text = text,
                reference = reference,
                versionName = prefs.getString(KEY_VERSION, "KJV") ?: "KJV",
            )
        }
    }
}

class VotdGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val votd = VotdWidgetManager.readVotd(context)
        val bookId = Ari.decodeBook(votd.ari).coerceAtLeast(1)
        val chapter = Ari.decodeChapter(votd.ari).coerceAtLeast(1)
        val verse = Ari.decodeVerse(votd.ari).coerceAtLeast(1)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("hisword://verse/$bookId/$chapter/$verse")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(16.dp)
                        .background(GlanceTheme.colors.surface)
                        .clickable(actionStartActivity(openIntent))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "VERSE OF THE DAY",
                            style = TextStyle(
                                color = GlanceTheme.colors.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Spacer(modifier = GlanceModifier.defaultWeight())
                        Text(
                            text = votd.versionName,
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }

                    Spacer(modifier = GlanceModifier.height(6.dp))

                    Text(
                        text = "\u201C${votd.text}\u201D",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 14.sp,
                            fontStyle = FontStyle.Italic,
                        ),
                        maxLines = 4,
                    )

                    Spacer(modifier = GlanceModifier.height(8.dp))

                    Text(
                        text = "\u2014 ${votd.reference}",
                        style = TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
    }
}

class VotdWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = VotdGlanceWidget()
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
