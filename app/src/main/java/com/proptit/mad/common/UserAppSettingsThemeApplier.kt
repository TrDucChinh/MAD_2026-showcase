package com.proptit.mad.common

import androidx.appcompat.app.AppCompatDelegate
import com.proptit.mad.domain.model.AppTheme
import com.proptit.mad.domain.model.UserAppSettings
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Đồng bộ theme từ [UserAppSettings] sang [BasePrefers] + [AppCompatDelegate].
 * Gọi sau khi load Firestore hoặc sau khi user đổi theme trong Cài đặt.
 */
@Singleton
class UserAppSettingsThemeApplier @Inject constructor(
    private val prefs: BasePrefers,
) {
    fun apply(settings: UserAppSettings) {
        prefs.settingsDarkMode = settings.theme == AppTheme.DARK
        AppCompatDelegate.setDefaultNightMode(
            if (settings.theme == AppTheme.DARK) {
                AppCompatDelegate.MODE_NIGHT_YES
            } else {
                AppCompatDelegate.MODE_NIGHT_NO
            },
        )
    }
}
