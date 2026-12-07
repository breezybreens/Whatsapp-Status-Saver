package com.breens.whatsappstatussaver.core.save

import android.net.Uri
import com.breens.whatsappstatussaver.core.model.StatusItem

sealed interface SaveResult {
    data class Saved(val uri: Uri) : SaveResult
    data class AlreadySaved(val uri: Uri) : SaveResult
    data class Failed(val reason: String) : SaveResult
}

interface SaveRepository {
    suspend fun save(item: StatusItem): SaveResult
}
