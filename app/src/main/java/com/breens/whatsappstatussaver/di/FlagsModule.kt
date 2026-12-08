package com.breens.whatsappstatussaver.di

import android.content.Context
import com.breens.whatsappstatussaver.BuildConfig
import com.breens.whatsappstatussaver.core.flags.DefaultFlags
import com.breens.whatsappstatussaver.core.flags.FeatureFlags
import com.breens.whatsappstatussaver.core.flags.RemoteConfigFlags
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object FlagsModule {

    @Provides
    @Singleton
    fun provideFeatureFlags(@ApplicationContext context: Context): FeatureFlags =
        // Builds without app/src/<type>/google-services.json have no Firebase app.
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            RemoteConfigFlags(FirebaseRemoteConfig.getInstance(), debug = BuildConfig.DEBUG)
        } else {
            DefaultFlags(debug = BuildConfig.DEBUG)
        }
}
