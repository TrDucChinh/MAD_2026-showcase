package com.proptit.baseapp.common

import android.content.Context
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.proptit.baseapp.BuildConfig
import com.proptit.baseapp.domain.model.Item
import com.proptit.baseapp.ultis.Constants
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


    // Notification preference
    var is_notification_scheduled: Boolean
        get() = mPrefs.getBoolean("is_notification_scheduled", true)
        set(value) = mPrefs.edit { putBoolean("is_notification_scheduled", value) }

    // Ad configuration preferences
    var appopen_resume: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.appopen_resume), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.appopen_resume), value) }

    var native_splash: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.native_splash), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.native_splash), value) }

    var inter_splash: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.inter_splash), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.inter_splash), value) }

    var native_language: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.native_language), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.native_language), value) }

    var native_language_2: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.native_language_2), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.native_language_2), value) }

    var native_onboarding: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.native_onboarding), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.native_onboarding), value) }

    var native_onboarding_fullscreen: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.native_onboarding_fullscreen), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.native_onboarding_fullscreen), value) }

    var native_welcome: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.native_welcome), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.native_welcome), value) }

    var Banner_all: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.Banner_all), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.Banner_all), value) }

    var Banner_home_collapsible: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.Banner_home_collapsible), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.Banner_home_collapsible), value) }

    var Native_home: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.Native_home), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.Native_home), value) }

    var Native_toptrending: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.Native_toptrending), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.Native_toptrending), value) }

    var native_categories: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.native_categories), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.native_categories), value) }

    var native_viewcategories: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.native_viewcategories), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.native_viewcategories), value) }

    var intersitial_backhome: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.intersitial_backhome), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.intersitial_backhome), value) }

    var intersitial_setwallpaper: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.intersitial_setwallpaper), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.intersitial_setwallpaper), value) }

    var native_viewwallpaper: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.native_viewwallpaper), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.native_viewwallpaper), value) }

    var reward_gif: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.reward_gif), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.reward_gif), value) }

    var intersitial_viewhistory: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.intersitial_viewhistory), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.intersitial_viewhistory), value) }

    var native_sucsess: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.native_sucsess), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.native_sucsess), value) }

    var native_exit: Boolean
        get() = mPrefs.getBoolean(getPrefName(Constants.native_exit), true)
        set(value) = mPrefs.edit { putBoolean(getPrefName(Constants.native_exit), value) }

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
