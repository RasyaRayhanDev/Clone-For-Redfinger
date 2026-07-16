package com.rasya.appforrf.runtime

import com.rasya.appforrf.data.CloneProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContainerIdentityTest {
    @Test
    fun packageNameIsStableUniqueAndValid() {
        val first = ContainerIdentity.packageName("profile-one")
        val again = ContainerIdentity.packageName("profile-one")
        val second = ContainerIdentity.packageName("profile-two")

        assertEquals(first, again)
        assertNotEquals(first, second)
        assertTrue(first.matches(Regex("[a-z][a-z0-9_.]+")))
        assertTrue(first.startsWith("com.rasya.appforrf.container.c"))
    }

    @Test
    fun labelUsesGuestNameAndCloneNumber() {
        val profile = CloneProfile(
            id = "profile",
            sourcePackage = "com.ss.android.ugc.trill",
            sourceLabel = "TikTok",
            displayName = "Personal",
            createdAt = 1L,
            cloneNumber = 2
        )

        assertEquals("TikTok 2", ContainerIdentity.label(profile))
    }
}
