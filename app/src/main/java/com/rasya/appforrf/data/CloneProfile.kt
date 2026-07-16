package com.rasya.appforrf.data

data class CloneProfile(
    val id: String,
    val sourcePackage: String,
    val sourceLabel: String,
    val displayName: String,
    val createdAt: Long,
    val lastLaunchedAt: Long? = null,
    val guestApkPath: String? = null,
    val runtimeState: String = "shortcut",
    val virtualUserId: Int = 0,
    val cloneNumber: Int = 0,
    val containerPackage: String? = null
)
