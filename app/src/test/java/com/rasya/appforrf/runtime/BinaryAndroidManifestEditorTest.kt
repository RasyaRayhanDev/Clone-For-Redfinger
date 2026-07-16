package com.rasya.appforrf.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

class BinaryAndroidManifestEditorTest {
    @Test
    fun replacesContainerIdentityInCompiledManifest() {
        val root = File(checkNotNull(System.getProperty("appforrf.rootDir")))
        val template = File(
            root,
            "app/build/generated/container-assets/debug/containers/container-template.apk"
        )
        assertTrue("Container template was not generated", template.isFile)

        val original = ZipFile(template).use { zip ->
            zip.getInputStream(zip.getEntry("AndroidManifest.xml")).readBytes()
        }
        val targetPackage = "com.rasya.appforrf.container.c1234567890abcdef"
        val patched = BinaryAndroidManifestEditor.replaceStrings(
            original,
            linkedMapOf(
                ContainerIdentity.TEMPLATE_PACKAGE to targetPackage,
                ContainerIdentity.LABEL_PLACEHOLDER to "TikTok 2",
                ContainerIdentity.GUEST_PACKAGE_PLACEHOLDER to "com.ss.android.ugc.trill",
                ContainerIdentity.CLONE_NUMBER_PLACEHOLDER to "2",
                ContainerIdentity.VERSION_PLACEHOLDER to ContainerIdentity.CURRENT_VERSION
            )
        )
        val strings = BinaryAndroidManifestEditor.strings(patched)

        assertFalse(strings.any { it.contains(ContainerIdentity.TEMPLATE_PACKAGE) })
        assertFalse(strings.contains(ContainerIdentity.LABEL_PLACEHOLDER))
        assertFalse(strings.contains(ContainerIdentity.GUEST_PACKAGE_PLACEHOLDER))
        assertTrue(strings.any { it.contains(targetPackage) })
        assertTrue(strings.contains("TikTok 2"))
        assertTrue(strings.contains("com.ss.android.ugc.trill"))
        assertTrue(strings.contains(ContainerIdentity.CURRENT_VERSION))
    }
}
