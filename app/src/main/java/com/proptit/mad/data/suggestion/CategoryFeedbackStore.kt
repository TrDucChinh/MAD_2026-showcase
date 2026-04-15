package com.proptit.mad.data.suggestion

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.first
import java.util.LinkedHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Feedback mechanism (offline):
 * - Nếu user sửa category → lưu "note_normalized -> categoryId"
 * - Lần sau gặp note tương tự → ưu tiên override trước rule/ML
 *
 * Giữ tối đa [MAX_ENTRIES] để nhẹ và dễ demo.
 */
@Singleton
class CategoryFeedbackStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val gson: Gson,
) {
    suspend fun getOverrideCategoryId(note: String): String? {
        val key = normalizeKey(note)
        if (key.isBlank()) return null
        val map = loadAll()
        return map[key]
    }

    suspend fun recordCorrection(note: String, categoryId: String) {
        val key = normalizeKey(note)
        if (key.isBlank() || categoryId.isBlank()) return
        val map = loadAll().toMutableMap()
        map.remove(key)
        map[key] = categoryId
        val trimmed = LinkedHashMap<String, String>()
        // giữ thứ tự insertion, cắt bớt entry cũ
        val start = maxOf(0, map.size - MAX_ENTRIES)
        map.entries.drop(start).forEach { trimmed[it.key] = it.value }
        persist(trimmed)
    }

    private suspend fun loadAll(): Map<String, String> {
        val raw = dataStore.data.first()[KEY_JSON].orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val t = object : TypeToken<Map<String, String>>() {}.type
            gson.fromJson<Map<String, String>>(raw, t) ?: emptyMap()
        }.getOrDefault(emptyMap())
    }

    private suspend fun persist(map: Map<String, String>) {
        val json = gson.toJson(map)
        dataStore.edit { prefs -> prefs[KEY_JSON] = json }
    }

    private fun normalizeKey(note: String): String {
        // note key: normalize + giữ nguyên khoảng trắng để "cho meo an" khớp ổn
        return TextNormalizer.normalizeForAi(note)
    }

    companion object {
        private val KEY_JSON = stringPreferencesKey("ai_category_feedback_v1")
        private const val MAX_ENTRIES = 200
    }
}

