package com.breens.whatsappstatussaver.navigation

import kotlinx.serialization.Serializable

/** Type-safe Navigation Compose destinations (spec 2.1 R2). */
/** Welcome, the first onboarding step. */
@Serializable
data object OnboardingRoute

/**
 * "Which WhatsApp do you use?": onboarding's second step, or Settings › WhatsApp apps when
 * [fromSettings].
 */
@Serializable
data class AppsRoute(val fromSettings: Boolean = false)

/** Top-level tabs, shown with the bottom navigation bar. */
@Serializable
data object StatusesRoute

@Serializable
data object SavedRoute

@Serializable
data object SettingsRoute

/**
 * The full-screen viewer (spec 2.2), opened on [startIndex] of the list the grid put in
 * `ViewerQueue`.
 */
@Serializable
data class ViewerRoute(val startIndex: Int)
