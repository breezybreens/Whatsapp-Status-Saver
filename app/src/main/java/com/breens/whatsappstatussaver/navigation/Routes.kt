package com.breens.whatsappstatussaver.navigation

import kotlinx.serialization.Serializable

/** Type-safe Navigation Compose destinations (spec 2.1 R2). */
@Serializable
data object OnboardingRoute

/** Top-level tabs, shown with the bottom navigation bar. */
@Serializable
data object StatusesRoute

@Serializable
data object SavedRoute

@Serializable
data object SettingsRoute

/** Full-screen video. Replaced by the paged viewer later in M2 (spec 2.2). */
@Serializable
data class VideoRoute(val uri: String)
