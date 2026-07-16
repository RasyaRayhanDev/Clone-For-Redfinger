package com.rasya.appforrf.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CloneIdentityTest {
    @Test
    fun `legacy profiles receive numbers per source package`() {
        val profiles = listOf(
            profile("tt-first", "com.tiktok", "TikTok", 10L, userId = 1),
            profile("wa-first", "com.whatsapp", "WhatsApp", 20L, userId = 2),
            profile("tt-second", "com.tiktok", "TikTok", 30L, userId = 3)
        )

        val normalized = CloneIdentity.normalize(profiles).associateBy { it.id }

        assertEquals(1, normalized.getValue("tt-first").cloneNumber)
        assertEquals(1, normalized.getValue("wa-first").cloneNumber)
        assertEquals(2, normalized.getValue("tt-second").cloneNumber)
    }

    @Test
    fun `assigned clone number remains stable`() {
        val remaining = listOf(
            profile("tt-second", "com.tiktok", "TikTok", 30L, userId = 3, cloneNumber = 2)
        )

        assertEquals(2, CloneIdentity.normalize(remaining).single().cloneNumber)
        assertEquals(1, CloneIdentity.nextCloneNumber(remaining, "com.tiktok"))
        assertEquals("TikTok 2", CloneIdentity.taskLabel(remaining.single()))
    }

    private fun profile(
        id: String,
        packageName: String,
        label: String,
        createdAt: Long,
        userId: Int,
        cloneNumber: Int = 0
    ) = CloneProfile(
        id = id,
        sourcePackage = packageName,
        sourceLabel = label,
        displayName = label,
        createdAt = createdAt,
        virtualUserId = userId,
        cloneNumber = cloneNumber
    )
}
