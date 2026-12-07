package com.breens.whatsappstatussaver.di

import com.breens.whatsappstatussaver.core.access.StatusAccess
import com.breens.whatsappstatussaver.core.access.StatusAccessImpl
import com.breens.whatsappstatussaver.core.save.SaveRepository
import com.breens.whatsappstatussaver.core.save.SaveRepositoryImpl
import com.breens.whatsappstatussaver.core.saved.SavedRepository
import com.breens.whatsappstatussaver.core.saved.SavedRepositoryImpl
import com.breens.whatsappstatussaver.core.statuses.StatusRepository
import com.breens.whatsappstatussaver.core.statuses.StatusRepositoryImpl
import com.breens.whatsappstatussaver.preferences.data.PreferenceRepositoryImpl
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(impl: PreferenceRepositoryImpl): PreferencesRepository

    @Binds
    @Singleton
    abstract fun bindStatusAccess(impl: StatusAccessImpl): StatusAccess

    @Binds
    @Singleton
    abstract fun bindStatusRepository(impl: StatusRepositoryImpl): StatusRepository

    @Binds
    @Singleton
    abstract fun bindSaveRepository(impl: SaveRepositoryImpl): SaveRepository

    @Binds
    @Singleton
    abstract fun bindSavedRepository(impl: SavedRepositoryImpl): SavedRepository
}
