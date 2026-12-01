package com.adventdigital.hisword.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.adventdigital.hisword.data.local.AndroidBibleDatabase
import com.adventdigital.hisword.data.remote.ApiService
import com.adventdigital.hisword.domain.model.Label
import com.adventdigital.hisword.domain.model.Marker
import com.adventdigital.hisword.domain.repository.MarkerRepository
import com.benasher44.uuid.uuid4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class MarkerRepositoryImpl(
    private val db: AndroidBibleDatabase,
    private val api: ApiService,
) : MarkerRepository {

    private val syncJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override fun getMarkers(kind: Int?): Flow<List<Marker>> {
        val query = if (kind != null) {
            db.markerQueries.getMarkersByKind(kind.toLong())
        } else {
            db.markerQueries.getAllMarkers()
        }
        return query.asFlow().mapToList(Dispatchers.IO).map { rows ->
            rows.map { it.toMarker() }
        }
    }

    override fun getMarkersByAri(ari: Int): Flow<List<Marker>> {
        return db.markerQueries.getMarkersByAri(ari.toLong()).asFlow().mapToList(Dispatchers.IO).map { rows ->
            rows.map { it.toMarker() }
        }
    }

    override fun getMarkersByAriRange(startAri: Int, endAri: Int): Flow<List<Marker>> {
        return db.markerQueries.getMarkersByAriRange(startAri.toLong(), endAri.toLong())
            .asFlow().mapToList(Dispatchers.IO).map { rows -> rows.map { it.toMarker() } }
    }

    override fun getMarkersForLabel(labelId: Long): Flow<List<Marker>> {
        return db.markerQueries.getMarkersForLabel(labelId)
            .asFlow().mapToList(Dispatchers.IO).map { rows -> rows.map { it.toMarker() } }
    }

    override fun searchMarkers(query: String): Flow<List<Marker>> {
        return db.markerQueries.searchMarkersByCaption("%$query%")
            .asFlow().mapToList(Dispatchers.IO).map { rows -> rows.map { it.toMarker() } }
    }

    override suspend fun getMarker(id: Long): Marker? {
        return db.markerQueries.getMarkerById(id).executeAsOneOrNull()?.toMarker()
    }

    override suspend fun createMarker(marker: Marker): Marker {
        val now = Clock.System.now().toString()
        val gid = marker.gid.ifBlank { uuid4().toString() }
        db.markerQueries.insertMarker(
            id = null,
            gid = gid,
            server_id = null,
            user_id = marker.userId,
            bible_version_id = marker.bibleVersionId,
            ari = marker.ari.toLong(),
            kind = marker.kind.toLong(),
            caption = marker.caption,
            verse_count = marker.verseCount.toLong(),
            color = marker.color?.toLong(),
            start_offset = marker.startOffset?.toLong(),
            end_offset = marker.endOffset?.toLong(),
            is_synced = 0,
            created_at = marker.createdAt ?: now,
            updated_at = now,
            deleted_at = null,
        )

        val insertedId = db.markerQueries.lastInsertRowId().executeAsOne()
        val created = marker.copy(
            id = insertedId,
            gid = gid,
            createdAt = marker.createdAt ?: now,
            updatedAt = now,
        )
        enqueueJsonSync("marker", gid, "create", syncJson.encodeToString(created))
        return created
    }

    override suspend fun updateMarker(marker: Marker): Marker {
        val now = Clock.System.now().toString()
        db.markerQueries.updateMarker(
            ari = marker.ari.toLong(),
            kind = marker.kind.toLong(),
            caption = marker.caption,
            verse_count = marker.verseCount.toLong(),
            color = marker.color?.toLong(),
            start_offset = marker.startOffset?.toLong(),
            end_offset = marker.endOffset?.toLong(),
            is_synced = 0,
            updated_at = now,
            id = marker.id,
        )
        val updated = marker.copy(updatedAt = now)
        enqueueJsonSync("marker", updated.gid, "update", syncJson.encodeToString(updated))
        return updated
    }

    override suspend fun deleteMarker(id: Long) {
        val marker = getMarker(id) ?: return
        val now = Clock.System.now().toString()
        db.markerQueries.softDeleteMarker(deleted_at = now, updated_at = now, id = id)
        enqueueJsonSync("marker", marker.gid, "delete", syncJson.encodeToString(marker))
    }

    override suspend fun deleteMarkers(ids: List<Long>) {
        if (ids.isEmpty()) return
        val targets = ids.mapNotNull { getMarker(it) }
        val now = Clock.System.now().toString()
        db.markerQueries.softDeleteMarkers(deleted_at = now, updated_at = now, ids)
        targets.forEach { marker ->
            enqueueJsonSync("marker", marker.gid, "delete", syncJson.encodeToString(marker))
        }
    }

    override suspend fun getAllMarkersSnapshot(): List<Marker> {
        return db.markerQueries.getAllMarkersSnapshot().executeAsList().map { it.toMarker() }
    }

    override fun getLabels(): Flow<List<Label>> {
        return db.markerQueries.getAllLabels().asFlow().mapToList(Dispatchers.IO).map { rows ->
            rows.map { it.toLabel() }
        }
    }

    override suspend fun createLabel(label: Label): Label {
        val now = Clock.System.now().toString()
        val gid = label.gid.ifBlank { uuid4().toString() }
        db.markerQueries.insertLabel(
            id = null,
            gid = gid,
            server_id = null,
            user_id = label.userId,
            title = label.title,
            background_color = label.backgroundColor?.toLong(),
            is_synced = 0,
            created_at = label.createdAt ?: now,
            updated_at = now,
            deleted_at = null,
        )
        val insertedId = db.markerQueries.lastInsertRowId().executeAsOne()
        val created = label.copy(
            id = insertedId,
            gid = gid,
            createdAt = label.createdAt ?: now,
            updatedAt = now,
        )
        enqueueJsonSync("label", gid, "create", syncJson.encodeToString(created))
        return created
    }

    override suspend fun updateLabel(label: Label): Label {
        val now = Clock.System.now().toString()
        db.markerQueries.updateLabel(
            title = label.title,
            background_color = label.backgroundColor?.toLong(),
            updated_at = now,
            id = label.id,
        )
        val updated = label.copy(updatedAt = now)
        enqueueJsonSync("label", updated.gid, "update", syncJson.encodeToString(updated))
        return updated
    }

    override suspend fun deleteLabel(id: Long) {
        val existing = db.markerQueries.getAllLabels().executeAsList().firstOrNull { it.id == id }
        val now = Clock.System.now().toString()
        db.markerQueries.softDeleteLabel(deleted_at = now, updated_at = now, id = id)
        if (existing != null) {
            enqueueJsonSync("label", existing.gid, "delete", syncJson.encodeToString(existing.toLabel()))
        }
    }

    override suspend fun attachLabel(markerId: Long, labelId: Long) {
        db.markerQueries.attachLabel(markerId, labelId)
        val payload = syncJson.encodeToString(mapOf("marker_id" to markerId, "label_id" to labelId))
        enqueueJsonSync("marker_label", "$markerId:$labelId", "attach", payload)
    }

    override suspend fun detachLabel(markerId: Long, labelId: Long) {
        db.markerQueries.detachLabel(markerId, labelId)
        val payload = syncJson.encodeToString(mapOf("marker_id" to markerId, "label_id" to labelId))
        enqueueJsonSync("marker_label", "$markerId:$labelId", "detach", payload)
    }

    override suspend fun attachLabelBulk(markerIds: List<Long>, labelId: Long) {
        db.transaction {
            for (markerId in markerIds) {
                db.markerQueries.attachLabel(markerId, labelId)
            }
        }
        markerIds.forEach { markerId ->
            val payload = syncJson.encodeToString(mapOf("marker_id" to markerId, "label_id" to labelId))
            enqueueJsonSync("marker_label", "$markerId:$labelId", "attach", payload)
        }
    }

    override fun getLabelsForMarker(markerId: Long): Flow<List<Label>> {
        return db.markerQueries.getLabelsForMarker(markerId).asFlow().mapToList(Dispatchers.IO).map { rows ->
            rows.map { it.toLabel() }
        }
    }

    private fun enqueueJsonSync(entityType: String, entityId: String, action: String, payloadJson: String) {
        val now = Clock.System.now().toString()
        db.syncQueries.insertSyncQueueItem(
            entity_type = entityType,
            entity_id = entityId,
            action = action,
            payload = payloadJson,
            created_at = now,
        )
    }
}

private fun com.adventdigital.hisword.data.local.Markers.toMarker() = Marker(
    id = id,
    gid = gid,
    userId = user_id,
    bibleVersionId = bible_version_id,
    ari = ari.toInt(),
    kind = kind.toInt(),
    caption = caption,
    verseCount = verse_count.toInt(),
    color = color?.toInt(),
    startOffset = start_offset?.toInt(),
    endOffset = end_offset?.toInt(),
    createdAt = created_at,
    updatedAt = updated_at,
)

private fun com.adventdigital.hisword.data.local.Labels.toLabel() = Label(
    id = id,
    gid = gid,
    userId = user_id,
    title = title,
    backgroundColor = background_color?.toInt(),
    createdAt = created_at,
    updatedAt = updated_at,
)
