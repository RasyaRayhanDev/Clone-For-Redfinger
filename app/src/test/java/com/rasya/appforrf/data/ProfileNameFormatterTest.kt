package com.rasya.appforrf.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileNameFormatterTest {
    @Test
    fun firstNameUsesSourceAppLabel() {
        assertEquals("WhatsApp", ProfileNameFormatter.defaultName("WhatsApp", emptyList()))
    }

    @Test
    fun duplicateNameGetsSequentialSuffix() {
        assertEquals("WhatsApp #3", ProfileNameFormatter.defaultName("WhatsApp", listOf("WhatsApp", "WhatsApp #2")))
    }
}
