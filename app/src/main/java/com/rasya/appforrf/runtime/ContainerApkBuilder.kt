package com.rasya.appforrf.runtime

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import com.rasya.appforrf.data.CloneProfile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.concurrent.ConcurrentHashMap

class ContainerApkBuilder(private val context: Context) {
    fun build(profile: CloneProfile): File {
        val fileToken = ContainerIdentity.packageName(profile).substringAfterLast('.')
        return synchronized(buildLocks.getOrPut(fileToken, ::Any)) {
            buildLocked(profile, fileToken)
        }
    }

    private fun buildLocked(profile: CloneProfile, fileToken: String): File {
        val directory = File(context.filesDir, "containers").apply { mkdirs() }
        check(directory.isDirectory) { "Unable to create the container workspace." }
        val unsigned = File.createTempFile("$fileToken-", ".unsigned.apk", directory)
        val output = File(directory, "$fileToken.apk")
        val temporaryOutput = File.createTempFile("$fileToken-", ".signing.apk", directory)
        temporaryOutput.delete()

        try {
            writeCustomizedTemplate(profile, unsigned)
            val key = ContainerSigningKey.getOrCreate()
            val signerConfig = ApkSigner.SignerConfig.Builder(
                "AppForRF local container",
                key.privateKey,
                listOf(key.certificate)
            ).build()
            ApkSigner.Builder(listOf(signerConfig))
                .setInputApk(unsigned)
                .setOutputApk(temporaryOutput)
                .setMinSdkVersion(26)
                .setV1SigningEnabled(false)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(true)
                .setV4SigningEnabled(false)
                .setAlignmentPreserved(false)
                .build()
                .sign()

            check(temporaryOutput.isFile && temporaryOutput.length() > 0) {
                "The signed container APK was not created."
            }
            val verification = ApkVerifier.Builder(temporaryOutput)
                .setMinCheckedPlatformVersion(26)
                .build()
                .verify()
            check(verification.isVerified && verification.isVerifiedUsingV2Scheme) {
                "The generated container APK failed signature verification: ${verification.errors}"
            }
            output.delete()
            check(temporaryOutput.renameTo(output)) {
                "Unable to finalize the container APK."
            }
            return output
        } finally {
            unsigned.delete()
            temporaryOutput.delete()
        }
    }

    private fun writeCustomizedTemplate(profile: CloneProfile, output: File) {
        val replacements = linkedMapOf(
            ContainerIdentity.TEMPLATE_PACKAGE to ContainerIdentity.packageName(profile),
            ContainerIdentity.LABEL_PLACEHOLDER to ContainerIdentity.label(profile),
            ContainerIdentity.GUEST_PACKAGE_PLACEHOLDER to profile.sourcePackage,
            ContainerIdentity.CLONE_NUMBER_PLACEHOLDER to profile.cloneNumber.toString(),
            ContainerIdentity.VERSION_PLACEHOLDER to ContainerIdentity.CURRENT_VERSION
        )
        val launcherIcon = renderLauncherIcon(profile.sourcePackage)

        context.assets.open(ContainerIdentity.TEMPLATE_ASSET).use { template ->
            ZipInputStream(template.buffered()).use { zipInput ->
                ZipOutputStream(FileOutputStream(output).buffered()).use { zipOutput ->
                    var foundManifest = false
                    var foundResourceTable = false
                    var foundLauncherIcon = false
                    val writtenEntries = mutableSetOf<String>()
                    var entry = zipInput.nextEntry
                    while (entry != null) {
                        if (!entry.isSignatureEntry() && writtenEntries.add(entry.name)) {
                            val outputEntry = ZipEntry(entry.name).apply { time = 0L }
                            when {
                                entry.isDirectory -> {
                                    zipOutput.putNextEntry(outputEntry)
                                }

                                entry.name == MANIFEST_ENTRY -> {
                                    foundManifest = true
                                    val manifest = BinaryAndroidManifestEditor.replaceStrings(
                                        zipInput.readBytes(),
                                        replacements
                                    )
                                    zipOutput.putNextEntry(outputEntry)
                                    zipOutput.write(manifest)
                                }

                                entry.name == RESOURCE_TABLE_ENTRY -> {
                                    foundResourceTable = true
                                    val resourceTable = zipInput.readBytes()
                                    outputEntry.prepareStoredEntry(resourceTable)
                                    zipOutput.putNextEntry(outputEntry)
                                    zipOutput.write(resourceTable)
                                }

                                entry.name == LAUNCHER_ICON_ENTRY -> {
                                    foundLauncherIcon = true
                                    outputEntry.prepareStoredEntry(launcherIcon)
                                    zipOutput.putNextEntry(outputEntry)
                                    zipOutput.write(launcherIcon)
                                }

                                else -> {
                                    zipOutput.putNextEntry(outputEntry)
                                    zipInput.copyTo(zipOutput)
                                }
                            }
                            zipOutput.closeEntry()
                        }
                        zipInput.closeEntry()
                        entry = zipInput.nextEntry
                    }
                    check(foundManifest) { "Container template has no AndroidManifest.xml." }
                    check(foundResourceTable) { "Container template has no resources.arsc." }
                    check(foundLauncherIcon) { "Container template has no launcher icon resource." }
                }
            }
        }
    }

    private fun renderLauncherIcon(packageName: String): ByteArray {
        val drawable = context.packageManager.getApplicationIcon(packageName)
        val bitmap = drawable.toBitmap(
            width = LAUNCHER_ICON_SIZE,
            height = LAUNCHER_ICON_SIZE,
            config = Bitmap.Config.ARGB_8888
        )
        return ByteArrayOutputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                "Unable to render the source application icon."
            }
            output.toByteArray()
        }
    }

    private fun ZipEntry.prepareStoredEntry(bytes: ByteArray) {
        val checksum = CRC32().apply { update(bytes) }.value
        method = ZipEntry.STORED
        size = bytes.size.toLong()
        compressedSize = bytes.size.toLong()
        crc = checksum
    }

    private fun ZipEntry.isSignatureEntry(): Boolean {
        val upper = name.uppercase()
        if (!upper.startsWith("META-INF/")) return false
        return upper == "META-INF/MANIFEST.MF" ||
            upper.endsWith(".SF") ||
            upper.endsWith(".RSA") ||
            upper.endsWith(".DSA") ||
            upper.endsWith(".EC")
    }

    private companion object {
        const val MANIFEST_ENTRY = "AndroidManifest.xml"
        const val RESOURCE_TABLE_ENTRY = "resources.arsc"
        const val LAUNCHER_ICON_ENTRY = "res/drawable/ic_launcher.png"
        const val LAUNCHER_ICON_SIZE = 256
        val buildLocks = ConcurrentHashMap<String, Any>()
    }
}
