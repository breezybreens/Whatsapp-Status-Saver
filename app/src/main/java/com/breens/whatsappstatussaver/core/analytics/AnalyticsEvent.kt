package com.breens.whatsappstatussaver.core.analytics

import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.WhatsAppApp

/**
 * A product analytics event. Names and properties follow docs/SPEC-2.0.md §2.4.
 * Never put file names, URIs or anything that identifies a person in here.
 */
data class AnalyticsEvent(
    val name: String,
    val properties: Map<String, Any> = emptyMap(),
)

/** Where a save or share was started from. */
enum class Surface(val key: String) { Grid("grid"), Viewer("viewer"), Notification("notification") }

object Events {
    fun appOpened(source: String = "launcher") = event("app_opened", "source" to source)

    fun onboardingStarted() = event("onboarding_started")

    fun onboardingCompleted() = event("onboarding_completed")

    fun permissionRequested(app: WhatsAppApp, strategy: String) =
        event("permission_requested", "app" to app.analyticsKey, "strategy" to strategy)

    /** [reason] is set when not granted: wrong_folder, cancelled or denied. */
    fun permissionResult(app: WhatsAppApp, granted: Boolean, reason: String? = null) =
        event("permission_result", "app" to app.analyticsKey, "granted" to granted, "reason" to reason)

    fun statusesLoaded(images: Int, videos: Int, loadMs: Long, apps: String) =
        event("statuses_loaded", "images" to images, "videos" to videos, "load_ms" to loadMs, "app_filter" to apps)

    fun tabChanged(tab: String) = event("tab_changed", "tab" to tab)

    fun mediaOpened(kind: MediaKind, position: Int? = null, isNew: Boolean? = null) =
        event("media_opened", "kind" to kind.analyticsKey, "position" to position, "is_new" to isNew)

    fun mediaSaved(kind: MediaKind, surface: Surface, alreadySaved: Boolean = false, count: Int = 1) = event(
        "media_saved",
        "kind" to kind.analyticsKey,
        "surface" to surface.key,
        "count" to count,
        "already_saved" to alreadySaved,
    )

    fun mediaSaveFailed(kind: MediaKind, error: String) =
        event("media_save_failed", "kind" to kind.analyticsKey, "error" to error)

    fun mediaShared(kind: MediaKind, surface: Surface) =
        event("media_shared", "kind" to kind.analyticsKey, "surface" to surface.key)

    fun mediaReposted(kind: MediaKind, surface: Surface) =
        event("media_reposted", "kind" to kind.analyticsKey, "surface" to surface.key)

    /** A bulk action from multi-select: [action] is save, share or delete. */
    fun multiselectUsed(action: String, count: Int) =
        event("multiselect_used", "action" to action, "count" to count)

    /**
     * [source] is what found the statuses: worker (periodic check) or observer (live watch).
     * [latencyS] is seconds from the newest file's write to the notification (experiment metric).
     */
    fun notificationShown(count: Int, source: String, latencyS: Long? = null) =
        event("notification_shown", "count" to count, "source" to source, "latency_s" to latencyS)

    /** The "Turn on" banner on the Statuses tab: [action] is shown, turn_on or dismiss (experiment opt-in rate). */
    fun notifyBanner(action: String) = event("notify_banner", "action" to action)

    /** The live watch started, listening to [folders] status folders. */
    fun watcherStarted(folders: Int) = event("watcher_started", "folders" to folders)

    /** [reason]: off, user, timeout, no_access or system. */
    fun watcherStopped(reason: String, minutes: Long) =
        event("watcher_stopped", "reason" to reason, "minutes" to minutes)

    /** [action] is save, save_all, share, open, view or undo. */
    fun notificationAction(action: String) = event("notification_action", "action" to action)

    fun settingChanged(setting: String, value: Any) =
        event("setting_changed", "setting" to setting, "value" to value)

    private fun event(name: String, vararg properties: Pair<String, Any?>) = AnalyticsEvent(
        name = name,
        properties = properties.mapNotNull { (key, value) -> value?.let { key to it } }.toMap(),
    )
}

/** Properties attached to every event. */
object SuperProperties {
    const val APP_VERSION = "app_version"
    const val ANDROID_API = "android_api"
    const val SOURCES = "sources"
    const val THEME = "theme"
    const val NOTIFY_ENABLED = "notify_enabled"

    /** Whether Remote Config offers new-status notifications: the A/B test group, for Mixpanel. */
    const val WATCHER_OFFERED = "watcher_offered"
}
