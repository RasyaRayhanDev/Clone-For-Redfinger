package com.rasya.appforrf.runtime

import android.content.Context
import com.rasya.appforrf.data.CloneProfile
import java.util.UUID

/** Adapter from AppForRF's dashboard to the imported BlackBox virtual runtime. */
class BlackBoxCloneEngine(private val context: Context) {
    private val containers = ContainerPackageManager(context)

    fun importInstalledApp(
        packageName: String,
        profileName: String,
        cloneNumber: Int
    ): Result<CloneProfile> = runCatching {
        val packageManager = context.packageManager
        val applicationInfo = packageManager.getApplicationInfo(packageName, 0)
        val id = UUID.randomUUID().toString()
        CloneProfile(
            id = id,
            sourcePackage = packageName,
            sourceLabel = applicationInfo.loadLabel(packageManager).toString(),
            displayName = profileName,
            createdAt = System.currentTimeMillis(),
            runtimeState = STATE_CONTAINER_PENDING,
            virtualUserId = 1,
            cloneNumber = cloneNumber,
            containerPackage = ContainerIdentity.packageName(id)
        )
    }

    fun launch(profile: CloneProfile): Result<CloneLaunchOutcome> =
        runCatching { containers.launch(profile) }

    fun remove(profile: CloneProfile) {
        containers.requestRemoval(profile)
        ClonePreviewStore().delete(profile)
    }

    companion object {
        const val STATE_CONTAINER_PENDING = "container_pending"
        const val STATE_INSTALLED = "blackbox_installed"
        const val STATE_RUNNING = "blackbox_running"
    }
}
