package com.rasya.appforrf.runtime

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.rasya.appforrf.data.CloneProfile
import top.niunaijun.blackbox.fake.frameworks.BActivityManager

class ClonePreviewStore {
    fun load(profile: CloneProfile): Bitmap? = runCatching {
        val bytes = BActivityManager.get().getTaskThumbnail(
            profile.sourcePackage,
            profile.virtualUserId
        ) ?: return@runCatching null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()

    fun delete(profile: CloneProfile) {
        runCatching {
            BActivityManager.get().deleteTaskThumbnail(
                profile.sourcePackage,
                profile.virtualUserId
            )
        }
    }
}
