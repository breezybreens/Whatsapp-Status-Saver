package com.breens.whatsappstatussaver.core.flags

import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.installations.FirebaseInstallations
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * [FeatureFlags] from Firebase Remote Config, which also runs the A/B test on new-status
 * notifications. Reads the values activated on an earlier launch, then fetches and activates new
 * ones in the background for the next launch.
 */
class RemoteConfigFlags(
    private val remoteConfig: FirebaseRemoteConfig,
    private val debug: Boolean,
) : FeatureFlags {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val values = scope.async {
        runCatching {
            remoteConfig.setConfigSettingsAsync(
                FirebaseRemoteConfigSettings.Builder()
                    // Debug builds fetch every launch so console changes show up straight away.
                    .setMinimumFetchIntervalInSeconds(if (debug) 0 else FETCH_INTERVAL_S)
                    .build(),
            ).await()
            remoteConfig.setDefaultsAsync(
                mapOf(FlagDefaults.STATUS_WATCHER to FlagDefaults.statusWatcher(debug)),
            ).await()
            // Loads the values activated on an earlier launch from disk.
            remoteConfig.ensureInitialized().await()
        }
        val statusWatcher = runCatching { remoteConfig.getBoolean(FlagDefaults.STATUS_WATCHER) }
            .getOrDefault(FlagDefaults.statusWatcher(debug))
        // For the next launch; this process keeps the values read above.
        scope.launch { runCatching { remoteConfig.fetchAndActivate().await() } }
        if (debug) logInstallationId()
        statusWatcher
    }

    override val statusWatcher: Flow<Boolean> = flow { emit(values.await()) }

    /** Register this ID as an A/B Testing test device to force a variant on this phone. */
    private fun logInstallationId() {
        FirebaseInstallations.getInstance().id.addOnSuccessListener { Log.d(TAG, "Firebase installation ID: $it") }
    }

    private companion object {
        const val TAG = "StatusSaverFlags"
        const val FETCH_INTERVAL_S = 12 * 60 * 60L
    }
}

/** [FeatureFlags] for builds without Firebase: the in-app defaults. */
class DefaultFlags(debug: Boolean) : FeatureFlags {
    override val statusWatcher: Flow<Boolean> = flow { emit(FlagDefaults.statusWatcher(debug)) }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { task ->
        val error = task.exception
        when {
            error != null -> cont.resumeWithException(error)
            task.isCanceled -> cont.cancel()
            else -> cont.resume(task.result)
        }
    }
}
