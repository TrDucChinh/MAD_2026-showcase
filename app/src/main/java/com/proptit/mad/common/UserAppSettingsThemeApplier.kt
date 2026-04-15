package com.proptit.mad.common

import androidx.appcompat.app.AppCompatDelegate
import com.proptit.mad.domain.model.UserAppSettings
import javax.inject.Inject
import javax.inject.Singleton

/** Chỉ giữ giao diện sáng, không còn áp dụng dark mode theo user settings. */
@Singleton
class UserAppSettingsThemeApplier @Inject constructor(
    private val prefs: BasePrefers,
) {
    fun apply(settings: UserAppSettings) {
        prefs.settingsDarkMode = false
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
    }
}
