package com.breens.whatsappstatussaver.core.statuses

import com.breens.whatsappstatussaver.core.access.AccessState
import com.breens.whatsappstatussaver.core.model.StatusItem

sealed interface StatusLoadResult {
    /** Newest first. Empty means the user hasn't viewed any statuses yet (or they expired). */
    data class Loaded(val items: List<StatusItem>) : StatusLoadResult

    /** The folder can no longer be read; ask for access again. */
    data object AccessLost : StatusLoadResult
}

interface StatusRepository {
    suspend fun load(access: AccessState.Granted): StatusLoadResult
}
