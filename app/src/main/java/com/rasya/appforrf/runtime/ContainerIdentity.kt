package com.rasya.appforrf.runtime

import com.rasya.appforrf.data.CloneIdentity
import com.rasya.appforrf.data.CloneProfile
import java.security.MessageDigest

object ContainerIdentity {
    const val TEMPLATE_PACKAGE = "com.rasya.appforrf.container.template"
    const val LABEL_PLACEHOLDER = "__APPFORRF_CONTAINER_LABEL__"
    const val GUEST_PACKAGE_PLACEHOLDER = "__APPFORRF_GUEST_PACKAGE__"
    const val CLONE_NUMBER_PLACEHOLDER = "__APPFORRF_CLONE_NUMBER__"
    const val VERSION_PLACEHOLDER = "__APPFORRF_CONTAINER_VERSION__"
    const val CURRENT_VERSION = "2"
    const val TEMPLATE_ASSET = "containers/container-template.apk"

    fun packageName(profile: CloneProfile): String =
        profile.containerPackage ?: packageName(profile.id)

    fun packageName(profileId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(profileId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "com.rasya.appforrf.container.c${digest.take(24)}"
    }

    fun label(profile: CloneProfile): String = CloneIdentity.taskLabel(profile)
}
