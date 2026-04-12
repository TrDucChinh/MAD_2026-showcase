package com.proptit.mad.common

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.proptit.mad.BuildConfig
import com.proptit.mad.domain.model.Item
import com.proptit.mad.ultis.Constants
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BasePrefers @Inject constructor(private val context: Context) {

    companion object {
        @Volatile
        private var INSTANCE: BasePrefers? = null


        const val PREFS_CHILD_LOCALE_INDEX = "prefsLocaleIndex"
        const val PREFS_LOCALE = "prefsLocale"

        fun initPrefs(context: Context): BasePrefers {
            return INSTANCE ?: synchronized(this) {
                val instance = BasePrefers(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }

        fun getPrefsInstance(): BasePrefers {
            return INSTANCE ?: error("BasePrefers not initialized! Call initPrefs() first.")
        }
    }
    private val prefersIsFirstRequest = "prefersIsFirstRequest"

    private val mPrefs = PreferenceManager.getDefaultSharedPreferences(context)
    private val gson = Gson()

    // Version preferences
    var app_version_force_update: String
        get() = mPrefs.getString(getPrefName(Constants.app_version_force_update), BuildConfig.VERSION_NAME) ?: BuildConfig.VERSION_NAME
        set(value) = mPrefs.edit { putString(getPrefName(Constants.app_version_force_update), value) }

    var app_version_latest: String
        get() = mPrefs.getString(getPrefName(Constants.app_version_latest), BuildConfig.VERSION_NAME) ?: BuildConfig.VERSION_NAME
        set(value) = mPrefs.edit { putString(getPrefName(Constants.app_version_latest), value) }

    // User state preferences
    var newUser: Boolean
        get() = mPrefs.getBoolean("prefsNewUser${BuildConfig.VERSION_NAME}", true)
        set(value) = mPrefs.edit { putBoolean("prefsNewUser${BuildConfig.VERSION_NAME}", value) }

    var doneOnboard: Boolean
        get() = mPrefs.getBoolean("prefsOnBoard${BuildConfig.VERSION_NAME}", false)
        set(value) = mPrefs.edit { putBoolean("prefsOnBoard${BuildConfig.VERSION_NAME}", value) }

    var doneWelcome: Boolean
        get() = mPrefs.getBoolean("prefsWelcome${BuildConfig.VERSION_NAME}", false)
        set(value) = mPrefs.edit { putBoolean("prefsWelcome${BuildConfig.VERSION_NAME}", value) }

    // Locale preference
    var locale: String
        get() = mPrefs.getString(PREFS_LOCALE, "en") ?: "en"
        set(value) = mPrefs.edit { putString(PREFS_LOCALE, value) }

    var childLocaleIndex: Int
        get() = mPrefs.getInt(PREFS_CHILD_LOCALE_INDEX, 0) ?: 0
        set(value) = mPrefs.edit { putInt(PREFS_CHILD_LOCALE_INDEX, value) }


    // Notification preference (Cài đặt → Thông báo)
    var is_notification_scheduled: Boolean
        get() = mPrefs.getBoolean("is_notification_scheduled", true)
        set(value) = mPrefs.edit { putBoolean("is_notification_scheduled", value) }

    /** Chế độ tối: lưu trạng thái switch Cài đặt. */
    var settingsDarkMode: Boolean
        get() = mPrefs.getBoolean("pref_settings_dark_mode", false)
        set(value) = mPrefs.edit { putBoolean("pref_settings_dark_mode", value) }

    // Ad configuration preferences

    var restart_onboarding: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.restart_onboarding), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.restart_onboarding), value) }
    var isFirstRequestPermission
        get() = mPrefs.getBoolean(prefersIsFirstRequest, true)
        set(value) = mPrefs.edit { putBoolean(prefersIsFirstRequest, value) }

    // Complex data storage
    var listItemsFree: ArrayList<Item>
        get() = try {
            gson.fromJson(
                mPrefs.getString("prefsListThemeFreeHome", gson.toJson(arrayListOf<Item>())),
                object : TypeToken<ArrayList<Item>>() {}.type
            )
        } catch (e: Exception) {
            Timber.e(e, "Error getting theme list")
            arrayListOf()
        }
        set(value) = mPrefs.edit { putString("prefsListThemeFreeHome", gson.toJson(value)) }

    private fun getPrefName(name: String): String = "pref$name"

    // Clear all preferences
    fun clearPreferences() {
        mPrefs.edit { clear() }
    }
}
