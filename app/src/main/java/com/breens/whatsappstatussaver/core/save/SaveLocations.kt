package com.breens.whatsappstatussaver.core.save

import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.breens.whatsappstatussaver.core.model.MediaKind
import java.io.File

/** Where saved statuses live on each storage model. */
internal object SaveLocations {

    /** MediaStore collection for [kind] on the primary volume (Android 10+). */
    @RequiresApi(Build.VERSION_CODES.Q)
    fun collection(kind: MediaKind): Uri = when (kind) {
        MediaKind.Image -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        MediaKind.Video -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    }

    /** `Pictures/Statuses Saver` or `Movies/Statuses Saver` (Android 7–9). */
    @Suppress("DEPRECATION")
    fun publicDirectory(kind: MediaKind): File = File(
        Environment.getExternalStoragePublicDirectory(
            if (kind == MediaKind.Image) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_MOVIES,
        ),
        SaveNaming.FOLDER,
    )
}
