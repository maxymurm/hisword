package com.adventdigital.hisword.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import com.adventdigital.hisword.data.repository.SwordBibleReader
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.SwordModuleInitializer
import com.adventdigital.hisword.util.Ari
import org.koin.core.context.GlobalContext

/**
 * Exported Android ContentProvider (AB.13) mirroring AndroidBible's `BibleProvider`
 * so 3rd-party study tools, launchers, and Tasker scripts can query Bible verses and
 * installed SWORD versions via standard ContentResolver URIs:
 *
 * - `content://<applicationId>.provider/bible/verses/single/by-ari/<ari>?version=KJV`
 * - `content://<applicationId>.provider/bible/verses/range/by-ari/<startAri>/<endAri>?version=KJV`
 * - `content://<applicationId>.provider/bible/versions`
 */
class HisWordContentProvider : ContentProvider() {

    private var uriMatcher: UriMatcher? = null

    override fun onCreate(): Boolean {
        val ctx = context ?: return false
        val authority = "${ctx.packageName}.provider"
        uriMatcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(authority, "bible/verses/single/by-ari/#", CODE_SINGLE_ARI)
            addURI(authority, "bible/verses/range/by-ari/#/#", CODE_RANGE_ARI)
            addURI(authority, "bible/versions", CODE_VERSIONS)
        }
        return true
    }

    private fun resolveSwordManager(): SwordManager? {
        runCatching { GlobalContext.getOrNull()?.get<SwordManager>() }.getOrNull()?.let { return it }
        val ctx = context ?: return null
        return runCatching {
            val basePath = SwordModuleInitializer(ctx).getModulesBasePath()
            SwordManager(basePath).apply { loadModules() }
        }.getOrNull()
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val matcher = uriMatcher ?: return null
        val sword = resolveSwordManager() ?: return null
        val requestedVersion = uri.getQueryParameter("version")

        return when (matcher.match(uri)) {
            CODE_VERSIONS -> {
                val cursor = MatrixCursor(arrayOf("_id", "key", "name", "description", "language"))
                sword.getBibleModules().entries.forEachIndexed { idx, (key, config) ->
                    cursor.addRow(
                        arrayOf(
                            idx + 1L,
                            key,
                            config.moduleName,
                            config.description,
                            config.language,
                        ),
                    )
                }
                cursor
            }

            CODE_SINGLE_ARI -> {
                val ari = uri.lastPathSegment?.toIntOrNull() ?: return null
                val moduleKey = resolveModuleKey(sword, requestedVersion) ?: return null
                val cursor = MatrixCursor(VERSE_COLUMNS)
                appendVerseRow(cursor, 1L, sword, moduleKey, ari)
                cursor
            }

            CODE_RANGE_ARI -> {
                val segments = uri.pathSegments
                if (segments.size < 2) return null
                val startAri = segments[segments.size - 2].toIntOrNull() ?: return null
                val endAri = segments[segments.size - 1].toIntOrNull() ?: return null
                val moduleKey = resolveModuleKey(sword, requestedVersion) ?: return null

                val startBook = Ari.decodeBook(startAri)
                val startCh = Ari.decodeChapter(startAri)
                val startVs = Ari.decodeVerse(startAri).coerceAtLeast(1)
                val endBook = Ari.decodeBook(endAri)
                val endCh = Ari.decodeChapter(endAri)
                val endVs = Ari.decodeVerse(endAri).coerceAtLeast(startVs)

                val cursor = MatrixCursor(VERSE_COLUMNS)
                var rowId = 1L
                if (startBook == endBook && startCh == endCh) {
                    for (v in startVs..endVs.coerceAtMost(startVs + 200)) {
                        appendVerseRow(cursor, rowId++, sword, moduleKey, Ari.encode(startBook, startCh, v))
                    }
                } else {
                    appendVerseRow(cursor, rowId, sword, moduleKey, startAri)
                }
                cursor
            }

            else -> null
        }
    }

    private fun resolveModuleKey(sword: SwordManager, requested: String?): String? {
        val bibles = sword.getBibleModules()
        if (bibles.isEmpty()) return null
        if (!requested.isNullOrBlank()) {
            bibles.keys.find { it.equals(requested, ignoreCase = true) }?.let { return it }
        }
        return bibles.keys.firstOrNull()
    }

    private fun appendVerseRow(
        cursor: MatrixCursor,
        id: Long,
        sword: SwordManager,
        moduleKey: String,
        ari: Int,
    ) {
        val bookId = Ari.decodeBook(ari)
        val chapter = Ari.decodeChapter(ari)
        val verse = Ari.decodeVerse(ari)
        val def = SwordBibleReader.bookDefForId(bookId) ?: return
        val text = sword.readVerse(moduleKey, def.osisId, chapter, verse, stripMarkup = true)
        if (text.isNotBlank()) {
            cursor.addRow(arrayOf(id, ari, def.name, chapter, verse, text, moduleKey.uppercase()))
        }
    }

    override fun getType(uri: Uri): String? = when (uriMatcher?.match(uri)) {
        CODE_SINGLE_ARI -> "vnd.android.cursor.item/vnd.hisword.verse"
        CODE_RANGE_ARI -> "vnd.android.cursor.dir/vnd.hisword.verse"
        CODE_VERSIONS -> "vnd.android.cursor.dir/vnd.hisword.version"
        else -> null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        private const val CODE_SINGLE_ARI = 1
        private const val CODE_RANGE_ARI = 2
        private const val CODE_VERSIONS = 3
        private val VERSE_COLUMNS = arrayOf("_id", "ari", "book_name", "chapter", "verse", "text", "version")
    }
}
