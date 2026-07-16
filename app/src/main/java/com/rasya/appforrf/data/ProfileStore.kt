package com.rasya.appforrf.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class ProfileStore(context: Context) {
    private val preferences = context.getSharedPreferences("clone_profiles", Context.MODE_PRIVATE)

    fun load(): List<CloneProfile> = runCatching {
        val array = JSONArray(preferences.getString(KEY_PROFILES, "[]"))
        CloneIdentity.normalize(buildList {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                add(
                    CloneProfile(
                        id = item.getString("id"),
                        sourcePackage = item.getString("sourcePackage"),
                        sourceLabel = item.getString("sourceLabel"),
                        displayName = item.getString("displayName"),
                        createdAt = item.getLong("createdAt"),
                        lastLaunchedAt = item.takeIf { it.has("lastLaunchedAt") }?.getLong("lastLaunchedAt"),
                        guestApkPath = item.optString("guestApkPath").takeIf { it.isNotBlank() },
                        runtimeState = item.optString("runtimeState", "shortcut"),
                        virtualUserId = item.optInt("virtualUserId", 0),
                        cloneNumber = item.optInt("cloneNumber", 0),
                        containerPackage = item.optString("containerPackage")
                            .takeIf { it.isNotBlank() }
                    )
                )
            }
        })
    }.getOrDefault(emptyList())

    fun save(profiles: List<CloneProfile>) {
        val array = JSONArray()
        CloneIdentity.normalize(profiles).forEach { profile ->
            array.put(
                JSONObject().apply {
                    put("id", profile.id)
                    put("sourcePackage", profile.sourcePackage)
                    put("sourceLabel", profile.sourceLabel)
                    put("displayName", profile.displayName)
                    put("createdAt", profile.createdAt)
                    profile.lastLaunchedAt?.let { put("lastLaunchedAt", it) }
                    profile.guestApkPath?.let { put("guestApkPath", it) }
                    put("runtimeState", profile.runtimeState)
                    put("virtualUserId", profile.virtualUserId)
                    put("cloneNumber", profile.cloneNumber)
                    profile.containerPackage?.let { put("containerPackage", it) }
                }
            )
        }
        preferences.edit().putString(KEY_PROFILES, array.toString()).apply()
    }

    private companion object {
        const val KEY_PROFILES = "profiles"
    }
}
