package com.rasya.appforrf.runtime

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.rasya.appforrf.data.CloneProfile
import top.niunaijun.blackbox.fake.provider.FileProvider
import java.util.concurrent.ConcurrentHashMap

sealed interface CloneLaunchOutcome {
    data object GuestStarted : CloneLaunchOutcome
    data object ContainerInstallRequested : CloneLaunchOutcome
    data object InstallPermissionRequested : CloneLaunchOutcome
}

class ContainerPackageManager(private val context: Context) {
    private val packageManager = context.packageManager

    fun launch(profile: CloneProfile): CloneLaunchOutcome = ContainerBuildGate.run(
        ContainerIdentity.packageName(profile)
    ) {
        val containerPackage = ContainerIdentity.packageName(profile)
        if (installedConfigurationMatches(profile, containerPackage)) {
            val launchIntent = checkNotNull(packageManager.getLaunchIntentForPackage(containerPackage)) {
                "The clone container has no launcher activity."
            }
            context.startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return@run CloneLaunchOutcome.GuestStarted
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !packageManager.canRequestPackageInstalls()
        ) {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return@run CloneLaunchOutcome.InstallPermissionRequested
        }

        val apk = ContainerApkBuilder(context).build(profile)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.blackbox.FileProvider",
            apk
        )
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, APK_MIME_TYPE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
        )
        CloneLaunchOutcome.ContainerInstallRequested
    }

    fun requestRemoval(profile: CloneProfile) {
        val containerPackage = ContainerIdentity.packageName(profile)
        if (!isInstalled(containerPackage)) return
        context.startActivity(
            Intent(Intent.ACTION_DELETE, Uri.parse("package:$containerPackage"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    @Suppress("DEPRECATION")
    private fun installedConfigurationMatches(
        profile: CloneProfile,
        containerPackage: String
    ): Boolean = runCatching {
        val info = packageManager.getApplicationInfo(
            containerPackage,
            PackageManager.GET_META_DATA
        )
        info.loadLabel(packageManager).toString() == ContainerIdentity.label(profile) &&
            info.metaData?.getString(META_GUEST_PACKAGE) == profile.sourcePackage &&
            info.metaData?.getString(META_CONTAINER_VERSION) == ContainerIdentity.CURRENT_VERSION
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    private fun isInstalled(packageName: String): Boolean = runCatching {
        packageManager.getPackageInfo(packageName, 0)
        true
    }.getOrDefault(false)

    private companion object {
        const val META_GUEST_PACKAGE = "com.rasya.appforrf.GUEST_PACKAGE"
        const val META_CONTAINER_VERSION = "com.rasya.appforrf.CONTAINER_VERSION"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}

internal object ContainerBuildGate {
    private val activePackages = ConcurrentHashMap.newKeySet<String>()

    fun <T> run(packageName: String, block: () -> T): T {
        check(activePackages.add(packageName)) {
            "This clone container is already being prepared."
        }
        return try {
            block()
        } finally {
            activePackages.remove(packageName)
        }
    }
}
