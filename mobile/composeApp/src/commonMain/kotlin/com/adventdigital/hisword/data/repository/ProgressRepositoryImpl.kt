package com.adventdigital.hisword.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.adventdigital.hisword.data.local.AndroidBibleDatabase
import com.adventdigital.hisword.data.remote.ApiService
import com.adventdigital.hisword.domain.model.ProgressMark
import com.adventdigital.hisword.domain.model.ProgressMarkHistory
import com.adventdigital.hisword.domain.repository.ProgressRepository
import com.benasher44.uuid.uuid4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ProgressRepositoryImpl(
    private val db: AndroidBibleDatabase,
    private val api: ApiService,
) : ProgressRepository {

    private val syncJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override fun getProgressMarks(): Flow<List<ProgressMark>> {
        return db.markerQueries.getAllProgressMarks().asFlow().mapToList(Dispatchers.IO).map { rows ->
            rows.map { it.toProgressMark() }
        }
    }

    override suspend fun getProgressMark(preset: Int): ProgressMark? {
        return db.markerQueries.getProgressMarkByPreset(preset.toLong()).executeAsOneOrNull()?.toProgressMark()
    }

    override suspend fun createOrUpdate(progressMark: ProgressMark): ProgressMark {
        val now = Clock.System.now().toString()
        val existing = getProgressMark(progressMark.preset)

        if (existing != null) {
            db.markerQueries.insertProgressMarkHistory(
                progress_mark_id = existing.id,
                ari = existing.ari.toLong(),
                created_at = now,
            )
            db.markerQueries.updateProgressMark(
                ari = progressMark.ari.toLong(),
                caption = progressMark.caption,
                modify_time = now,
                updated_at = now,
                id = existing.id,
            )
            val updated = existing.copy(
                ari = progressMark.ari,
                caption = progressMark.caption,
                modifyTime = now,
                updatedAt = now,
            )
            enqueueSync(updated.gid, "update", syncJson.encodeToString(updated))
            return updated
        } else {
            val gid = progressMark.gid.ifBlank { uuid4().toString() }
            db.markerQueries.insertProgressMark(
                id = null,
                gid = gid,
                server_id = null,
                user_id = progressMark.userId,
                preset = progressMark.preset.toLong(),
                ari = progressMark.ari.toLong(),
                caption = progressMark.caption,
                modify_time = now,
                is_synced = 0,
                created_at = now,
                updated_at = now,
            )
            val insertedId = db.markerQueries.lastInsertRowId().executeAsOne()
            val created = progressMark.copy(
                id = insertedId,
                gid = gid,
                modifyTime = now,
                createdAt = now,
                updatedAt = now,
            )
            enqueueSync(gid, "create", syncJson.encodeToString(created))
            return created
        }
    }

    override suspend fun deleteProgressMark(id: Long) {
        val existing = db.markerQueries.getAllProgressMarks().executeAsList().firstOrNull { it.id == id }
        db.markerQueries.deleteProgressMark(id)
        if (existing != null) {
            enqueueSync(existing.gid, "delete", syncJson.encodeToString(existing.toProgressMark()))
        }
    }

    override fun getHistory(progressMarkId: Long): Flow<List<ProgressMarkHistory>> {
        return db.markerQueries.getProgressMarkHistory(progressMarkId).asFlow().mapToList(Dispatchers.IO).map { rows ->
            rows.map {
                ProgressMarkHistory(
                    id = it.id,
                    progressMarkId = it.progress_mark_id,
                    ari = it.ari.toInt(),
                    createdAt = it.created_at,
                )
            }
        }
    }

    private fun enqueueSync(gid: String, action: String, payloadJson: String) {
        db.syncQueries.insertSyncQueueItem(
            entity_type = "progress_mark",
            entity_id = gid,
            action = action,
            payload = payloadJson,
            created_at = Clock.System.now().toString(),
        )
    }
}

private fun com.adventdigital.hisword.data.local.Progress_marks.toProgressMark() = ProgressMark(
    id = id,
    gid = gid,
    userId = user_id,
    preset = preset.toInt(),
    ari = ari.toInt(),
    caption = caption,
    modifyTime = modify_time,
    createdAt = created_at,
    updatedAt = updated_at,
)
