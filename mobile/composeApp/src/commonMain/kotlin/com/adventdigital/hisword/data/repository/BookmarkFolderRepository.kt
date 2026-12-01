package com.adventdigital.hisword.data.repository

import com.adventdigital.hisword.data.local.AndroidBibleDatabase
import kotlinx.datetime.Clock

data class BookmarkFolder(
    val id: Long,
    val gid: String,
    val parentId: Long?,
    val name: String,
    val colorHex: String,
    val sortOrder: Int,
    val createdAt: String,
)

class BookmarkFolderRepository(
    private val db: AndroidBibleDatabase,
) {
    fun getAllFolders(): List<BookmarkFolder> = runCatching {
        db.syncQueries.getAllBookmarkFolders().executeAsList().map { row ->
            BookmarkFolder(
                id = row.id,
                gid = row.gid,
                parentId = row.parent_id,
                name = row.name,
                colorHex = row.color_hex,
                sortOrder = row.sort_order.toInt(),
                createdAt = row.created_at,
            )
        }
    }.getOrDefault(emptyList())

    fun createFolder(name: String, colorHex: String = "#4F46E5", parentId: Long? = null) {
        val now = Clock.System.now().toString()
        val gid = "fld_${Clock.System.now().toEpochMilliseconds()}_${name.hashCode()}"
        runCatching {
            db.syncQueries.insertBookmarkFolder(
                gid = gid,
                parent_id = parentId,
                name = name.trim(),
                color_hex = colorHex,
                sort_order = 0L,
                created_at = now,
            )
        }
    }

    fun updateFolder(id: Long, name: String, colorHex: String, parentId: Long?) {
        runCatching {
            db.syncQueries.updateBookmarkFolder(
                name = name.trim(),
                color_hex = colorHex,
                parent_id = parentId,
                id = id,
            )
        }
    }

    fun deleteFolder(id: Long) {
        runCatching { db.syncQueries.deleteBookmarkFolder(id) }
    }

    fun attachMarker(folderId: Long, markerId: Long) {
        runCatching { db.syncQueries.attachMarkerToFolder(folderId, markerId) }
    }

    fun detachMarker(folderId: Long, markerId: Long) {
        runCatching { db.syncQueries.detachMarkerFromFolder(folderId, markerId) }
    }

    fun getMarkerIdsInFolder(folderId: Long): Set<Long> = runCatching {
        db.syncQueries.getFolderMarkerIds(folderId).executeAsList().toSet()
    }.getOrDefault(emptySet())
}
