package com.proptit.mad.ui.setting

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.common.UserAppSettingsThemeApplier
import com.proptit.mad.domain.model.AppTheme
import com.proptit.mad.domain.model.UserAppSettings
import com.proptit.mad.domain.usecase.settings.GetOrCreateUserSettingsUseCase
import com.proptit.mad.domain.usecase.settings.UpdateUserAppSettingsUseCase
import com.proptit.mad.ultis.SingleLiveData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsScreenState(
    val loading: Boolean = false,
    val settings: UserAppSettings? = null,
)

@HiltViewModel
class SettingViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val getOrCreateUserSettings: GetOrCreateUserSettingsUseCase,
    private val updateUserAppSettings: UpdateUserAppSettingsUseCase,
    private val themeApplier: UserAppSettingsThemeApplier,
) : ViewModel() {

    private val _state = MutableLiveData(SettingsScreenState())
    val state: LiveData<SettingsScreenState> = _state

    /** Toast một lần khi lưu thành công. */
    val successEvent = SingleLiveData<String>()

    /** Toast lỗi (load / lưu). */
    val errorEvent = SingleLiveData<String>()

    private var lastStableSettings: UserAppSettings? = null

    fun loadSettings() {
        val uid = firebaseAuth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            errorEvent.value = ERROR_NOT_SIGNED_IN
            return
        }
        viewModelScope.launch {
            _state.value = SettingsScreenState(loading = true, settings = lastStableSettings)
            getOrCreateUserSettings(uid).fold(
                onSuccess = { s ->
                    lastStableSettings = s
                    themeApplier.apply(s)
                    _state.value = SettingsScreenState(loading = false, settings = s)
                },
                onFailure = { e ->
                    _state.value = SettingsScreenState(loading = false, settings = lastStableSettings)
                    errorEvent.value = e.message?.takeIf { it.isNotBlank() } ?: ERROR_LOAD
                },
            )
        }
    }

    fun onAutoCategoryToggled(enabled: Boolean) {
        val uid = firebaseAuth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            revertUiToLastStable()
            errorEvent.value = ERROR_NOT_SIGNED_IN
            return
        }
        viewModelScope.launch {
            _state.value = _state.value?.copy(loading = true)
            updateUserAppSettings(uid, isAutoCategory = enabled).fold(
                onSuccess = { s ->
                    lastStableSettings = s
                    _state.value = SettingsScreenState(loading = false, settings = s)
                    successEvent.value = SUCCESS_SAVED
                },
                onFailure = {
                    revertUiToLastStable()
                    _state.value = SettingsScreenState(loading = false, settings = lastStableSettings)
                    errorEvent.value = it.message?.takeIf { m -> m.isNotBlank() } ?: ERROR_SAVE
                },
            )
        }
    }

    fun onDarkModeToggled(isDark: Boolean) {
        val uid = firebaseAuth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            revertUiToLastStable()
            errorEvent.value = ERROR_NOT_SIGNED_IN
            return
        }
        val theme = AppTheme.fromDarkSwitch(isDark)
        viewModelScope.launch {
            _state.value = _state.value?.copy(loading = true)
            updateUserAppSettings(uid, theme = theme).fold(
                onSuccess = { s ->
                    lastStableSettings = s
                    themeApplier.apply(s)
                    _state.value = SettingsScreenState(loading = false, settings = s)
                    successEvent.value = SUCCESS_SAVED
                },
                onFailure = {
                    revertUiToLastStable()
                    _state.value = SettingsScreenState(loading = false, settings = lastStableSettings)
                    errorEvent.value = it.message?.takeIf { m -> m.isNotBlank() } ?: ERROR_SAVE
                },
            )
        }
    }

    private fun revertUiToLastStable() {
        lastStableSettings?.let { themeApplier.apply(it) }
    }

    companion object {
        const val SUCCESS_SAVED = "__saved__"
        const val ERROR_NOT_SIGNED_IN = "__auth__"
        const val ERROR_LOAD = "__load__"
        const val ERROR_SAVE = "__save__"
    }
}
