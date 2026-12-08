package com.breens.whatsappstatussaver.di

import android.content.Context
import com.breens.whatsappstatussaver.BuildConfig
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.CompositeTracker
import com.breens.whatsappstatussaver.core.analytics.FirebaseTracker
import com.breens.whatsappstatussaver.core.analytics.MixpanelTracker
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.analytics
import com.google.firebase.crashlytics.crashlytics
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AnalyticsModule {

    @Provides
    @Singleton
    fun provideAnalyticsTracker(@ApplicationContext context: Context): AnalyticsTracker = CompositeTracker(
        listOfNotNull(
            // Builds without app/google-services.json have no Firebase app; skip Firebase there.
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                FirebaseTracker(Firebase.analytics, Firebase.crashlytics)
            } else {
                null
            },
            MixpanelTracker(context, BuildConfig.MIXPANEL_TOKEN),
        ),
    )
}
