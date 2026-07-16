package com.rasya.appforrf.data

object CloneIdentity {
    fun normalize(profiles: List<CloneProfile>): List<CloneProfile> {
        if (profiles.isEmpty()) return profiles

        val normalizedById = mutableMapOf<String, CloneProfile>()
        profiles.groupBy { it.sourcePackage }.values.forEach { packageProfiles ->
            val usedNumbers = mutableSetOf<Int>()
            packageProfiles
                .sortedWith(
                    compareBy<CloneProfile> { it.createdAt }
                        .thenBy { it.virtualUserId }
                        .thenBy { it.id }
                )
                .forEach { profile ->
                    val requestedNumber = profile.cloneNumber
                    val assignedNumber = if (
                        requestedNumber > 0 && usedNumbers.add(requestedNumber)
                    ) {
                        requestedNumber
                    } else {
                        firstAvailableNumber(usedNumbers).also(usedNumbers::add)
                    }
                    normalizedById[profile.id] = profile.copy(cloneNumber = assignedNumber)
                }
        }
        return profiles.map { normalizedById.getValue(it.id) }
    }

    fun nextCloneNumber(profiles: List<CloneProfile>, packageName: String): Int {
        val usedNumbers = normalize(profiles)
            .asSequence()
            .filter { it.sourcePackage == packageName }
            .map { it.cloneNumber }
            .toSet()
        return firstAvailableNumber(usedNumbers)
    }

    fun taskLabel(profile: CloneProfile): String {
        val appLabel = profile.sourceLabel.trim().ifBlank { "Application" }
        val number = profile.cloneNumber.takeIf { it > 0 }
            ?: profile.virtualUserId.takeIf { it > 0 }
            ?: 1
        return "$appLabel $number"
    }

    fun taskLabel(
        profiles: List<CloneProfile>,
        packageName: String,
        virtualUserId: Int
    ): String? = normalize(profiles)
        .firstOrNull {
            it.sourcePackage == packageName && it.virtualUserId == virtualUserId
        }
        ?.let(::taskLabel)

    private fun firstAvailableNumber(usedNumbers: Set<Int>): Int {
        var number = 1
        while (number in usedNumbers) number++
        return number
    }
}
