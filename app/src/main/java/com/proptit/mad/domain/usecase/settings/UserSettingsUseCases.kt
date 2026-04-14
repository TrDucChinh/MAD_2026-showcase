package com.proptit.mad.domain.usecase.settings

import com.proptit.mad.domain.model.AppTheme
import com.proptit.mad.domain.model.UserAppSettings
import com.proptit.mad.domain.repository.UserSettingsRepository
import javax.inject.Inject

class GetOrCreateUserSettingsUseCase @Inject constructor(
    private val repository: UserSettingsRepository,
) {
    suspend operator fun invoke(userId: String): Result<UserAppSettings> =
        repository.getOrCreateDefault(userId)
}

class UpdateUserAppSettingsUseCase @Inject constructor(
    private val repository: UserSettingsRepository,
) {
    suspend operator fun invoke(
        userId: String,
        isAutoCategory: Boolean? = null,
        theme: AppTheme? = null,
    ): Result<UserAppSettings> = repository.updatePartial(userId, isAutoCategory, theme)
}
