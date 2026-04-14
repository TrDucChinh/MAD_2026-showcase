package com.proptit.mad.di

import com.proptit.mad.data.suggestion.KeywordCategorySuggestionService
import com.proptit.mad.domain.suggestion.CategorySuggestionPort
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SuggestionModule {

    @Binds
    @Singleton
    abstract fun bindCategorySuggestion(
        impl: KeywordCategorySuggestionService,
    ): CategorySuggestionPort
}
