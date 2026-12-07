package com.breens.whatsappstatussaver.core.saved

import android.net.Uri
import com.breens.whatsappstatussaver.core.model.SavedItem

/** What the app has saved (spec §3 "Saved"). */
interface SavedRepository {
    /**
     * Everything in our folders, newest first. On Android 10+ without a media read permission
     * this is only what this install saved; see the M2 findings in docs/SPEC-2.0.md.
     */
    suspend fun list(): List<SavedItem>

    /** Returns how many were removed. */
    suspend fun delete(uris: List<Uri>): Int
}
