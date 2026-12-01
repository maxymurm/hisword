package com.adventdigital.hisword.data.repository

import com.adventdigital.hisword.data.remote.ApiService
import com.adventdigital.hisword.domain.model.Devotional
import com.adventdigital.hisword.domain.repository.DevotionalRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class DevotionalRepositoryImpl(
    private val api: ApiService,
) : DevotionalRepository {

    private val _cache = MutableStateFlow<List<Devotional>>(emptyList())

    override fun getDevotionals(): Flow<List<Devotional>> = _cache.asStateFlow()

    override suspend fun getDevotional(id: Long): Devotional? {
        return _cache.value.find { it.id == id } ?: try {
            val fetched = api.getDevotional(id)
            _cache.value = (_cache.value.filterNot { it.id == fetched.id } + fetched)
            fetched
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun getDevotionalByDate(date: String): Devotional? {
        return _cache.value.find { it.publishDate == date }
    }

    override suspend fun syncDevotionals() {
        _cache.value = api.getDevotionals()
    }
}
