package com.proptit.mad.domain.repository

import com.proptit.mad.domain.model.AppTheme
import com.proptit.mad.domain.model.UserAppSettings

/**
 * Đọc/ghi cấu hình user trên Firestore.
 * Document: `settings/{userId}` — mỗi user một document, id trùng [FirebaseAuth.uid].
 */
interface UserSettingsRepository {

    /**
     * Lấy settings; nếu document chưa tồn tại thì tạo bản ghi mặc định và trả về.
     */
    suspend fun getOrCreateDefault(userId: String): Result<UserAppSettings>

    /**
     * Cập nhật một phần; merge trên server; [updated_at] do server ghi.
     */
    suspend fun updatePartial(
        userId: String,
        isAutoCategory: Boolean? = null,
        theme: AppTheme? = null,
    ): Result<UserAppSettings>
}
