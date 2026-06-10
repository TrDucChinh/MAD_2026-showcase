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
 * Kho lưu trữ phản hồi của user về phân loại danh mục (offline, dùng DataStore).
 *
 * ## Cơ chế:
 * - Khi user sửa danh mục gợi ý → ghi nhận mapping: `note_normalized → categoryId`
 * - Lần sau gặp giao dịch tương tự → ưu tiên override trước khi chạy rule/ML
 *
 * ## Lưu trữ:
 * - DataStore Preferences: key `ai_category_feedback_v1` → JSON string
 * - Format JSON: `{"an trua pho": "cat_id_001", "xang xe": "cat_id_002", ...}`
 * - Giới hạn tối đa [MAX_ENTRIES] entries để tránh tốn bộ nhớ
 * - Cơ chế LRU đơn giản: khi đầy → xóa các entry cũ nhất (insertion order)
 *
 * Singleton, inject bởi Hilt.
 */
@Singleton
class CategoryFeedbackStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val gson: Gson,
) {
    /**
     * Lấy category ID override từ feedback của user trước đó.
     *
     * @param note văn bản giao dịch (sẽ normalize trước khi tìm)
     * @return category ID nếu user từng sửa giao dịch tương tự, null nếu không có
     */
    suspend fun getOverrideCategoryId(note: String): String? {
        val key = normalizeKey(note)
        if (key.isBlank()) return null
        val map = loadAll()
        return map[key]
    }

    /**
     * Ghi nhận việc user đã sửa category cho một giao dịch.
     * Cập nhật map feedback và persist vào DataStore.
     *
     * @param note văn bản giao dịch
     * @param categoryId category ID mà user đã chọn
     */
    suspend fun recordCorrection(note: String, categoryId: String) {
        val key = normalizeKey(note)
        if (key.isBlank() || categoryId.isBlank()) return

        val map = loadAll().toMutableMap()

        // Xóa entry cũ (để insert lại ở cuối, maintain LRU order)
        map.remove(key)
        map[key] = categoryId

        // Cắt bớt nếu vượt quá MAX_ENTRIES (giữ [MAX_ENTRIES] entry mới nhất)
        val trimmed = LinkedHashMap<String, String>()
        val start = maxOf(0, map.size - MAX_ENTRIES)
        map.entries.drop(start).forEach { trimmed[it.key] = it.value }

        persist(trimmed)
    }

    /**
     * Đọc toàn bộ feedback map từ DataStore.
     * @return Map<normalizedNote, categoryId>, empty map nếu chưa có dữ liệu
     */
    private suspend fun loadAll(): Map<String, String> {
        val raw = dataStore.data.first()[KEY_JSON].orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val t = object : TypeToken<Map<String, String>>() {}.type
            gson.fromJson<Map<String, String>>(raw, t) ?: emptyMap()
        }.getOrDefault(emptyMap())
    }

    /**
     * Persist feedback map vào DataStore dưới dạng JSON string.
     * @param map feedback map cần lưu
     */
    private suspend fun persist(map: Map<String, String>) {
        val json = gson.toJson(map)
        dataStore.edit { prefs -> prefs[KEY_JSON] = json }
    }

    /**
     * Chuẩn hóa văn bản thành key cho feedback map.
     * Dùng [TextNormalizer.normalizeForAi] để đảm bảo "Ăn trưa" và "an trua" cùng key.
     *
     * @param note văn bản giao dịch thô
     * @return key đã chuẩn hóa
     */
    private fun normalizeKey(note: String): String {
        return TextNormalizer.normalizeForAi(note)
    }

    companion object {
        /** Key lưu trong DataStore Preferences */
        private val KEY_JSON = stringPreferencesKey("ai_category_feedback_v1")

        /** Số lượng entry tối đa trong feedback store */
        private const val MAX_ENTRIES = 200
    }
}
