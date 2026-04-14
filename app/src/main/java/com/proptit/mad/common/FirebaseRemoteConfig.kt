package com.proptit.mad.common

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.google.firebase.remoteconfig.FirebaseRemoteConfig as FirebaseSdkRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.google.firebase.remoteconfig.ktx.remoteConfigSettings
import com.proptit.mad.R
import com.proptit.mad.ultis.Constants

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseRemoteConfig @Inject constructor(
    private val remoteConfig: FirebaseSdkRemoteConfig,
) {

    private val _initAdsComplete = MutableLiveData(false)
    val initAdsComplete: LiveData<Boolean> = _initAdsComplete

    fun initRemoteConfig() {
        val configSettings = remoteConfigSettings {}
        remoteConfig.setConfigSettingsAsync(configSettings)
        remoteConfig.setDefaultsAsync(R.xml.remote_config_defaults)

        remoteConfig.fetchAndActivate()
        fetchRemoteConfig()
    }

    private fun fetchRemoteConfig() {
        val configSettings =
            FirebaseRemoteConfigSettings.Builder().setMinimumFetchIntervalInSeconds(0).build()
        remoteConfig.setConfigSettingsAsync(configSettings)
        remoteConfig.setDefaultsAsync(R.xml.remote_config_defaults)

        remoteConfig.fetchAndActivate().addOnCompleteListener {
            if (it.isSuccessful) {

                initIsShowAdPrefs(remoteConfig)

                val app_version_force_update = remoteConfig.getString(Constants.app_version_force_update)
                val app_version_latest = remoteConfig.getString(Constants.app_version_latest)

                BasePrefers.getPrefsInstance().app_version_force_update = app_version_force_update
                BasePrefers.getPrefsInstance().app_version_latest = app_version_latest
            }
            _initAdsComplete.postValue(true)
        }
    }

    private fun initIsShowAdPrefs(config: FirebaseSdkRemoteConfig) {

    }
}
