package com.rasya.appforrf.data

object ProfileNameFormatter {
    fun defaultName(appLabel: String, existingNames: Collection<String>): String {
        val base = appLabel.trim().ifBlank { "Application" }
        if (existingNames.none { it.equals(base, ignoreCase = true) }) return base
        var index = 2
        while (existingNames.any { it.equals("$base #$index", ignoreCase = true) }) {
            index++
        }
        return "$base #$index"
    }
}
