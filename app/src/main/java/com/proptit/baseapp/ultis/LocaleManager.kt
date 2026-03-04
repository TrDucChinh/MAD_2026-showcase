package com.proptit.baseapp.ultis

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.Build.VERSION_CODES
import androidx.annotation.RequiresApi
import androidx.preference.PreferenceManager
import com.proptit.baseapp.common.BasePrefers
import java.util.Locale

class LocaleManager(context: Context) {
    private val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)

    fun setLocale(c: Context): Context {
        return updateResources(c, language)
    }

    fun setNewLocale(c: Context, language: String): Context {
        persistLanguage(language)
        return updateResources(c, language)
    }

    val language: String
        get() = prefs.getString(BasePrefers.PREFS_LOCALE, LANGUAGE_ENGLISH) ?: LANGUAGE_ENGLISH

    @SuppressLint("ApplySharedPref")
    private fun persistLanguage(language: String) {
        // use commit() instead of apply(), because sometimes we kill the application process
        // immediately that prevents apply() from finishing
        prefs.edit().putString(BasePrefers.PREFS_LOCALE, language).commit()
    }

    private fun updateResources(c: Context, language: String): Context {
        var context = c
        val locale: Locale
        if (language.contains("-")) {
            val parts = language.split("-")
            val lang = parts[0]
            val country = parts[1]
            locale = Locale(lang, country)
        } else {
            locale = Locale(language)
        }
        Locale.setDefault(locale)

        val res = context.resources
        val config = Configuration(res.configuration)
        if (Build.VERSION.SDK_INT >= VERSION_CODES.N) {
            setLocaleForApi24(config, locale)
            context = context.createConfigurationContext(config)
        } else if (Build.VERSION.SDK_INT >= VERSION_CODES.JELLY_BEAN_MR1) {
            config.setLocale(locale)
            context = context.createConfigurationContext(config)
        } else {
            config.locale = locale
            res.updateConfiguration(config, res.displayMetrics)
        }
        return context
    }

    @RequiresApi(api = VERSION_CODES.N)
    private fun setLocaleForApi24(config: Configuration, target: Locale) {
        val set: MutableSet<Locale> = LinkedHashSet()
        // bring the target locale to the front of the list
        set.add(target)

//        val all = LocaleList.getDefault()
//        for (i in 0 until all.size()) {
//            // append other locales supported by the user
//            set.add(all[i])
//        }
        val locale = Locale.getDefault()

        val locales = set.toTypedArray<Locale>()
        config.setLocale(locale)
    }

    companion object {
        const val LANGUAGE_ENGLISH: String = "en"

        fun getLocale(res: Resources): Locale {
            val config = res.configuration
            return if (Build.VERSION.SDK_INT >= VERSION_CODES.N) config.locales[0] else config.locale
        }
    }
}