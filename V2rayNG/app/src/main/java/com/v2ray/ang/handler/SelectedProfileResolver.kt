package com.v2ray.ang.handler

/**
 * Resolves a selected profile while recovering from a stale index entry left by
 * a concurrent subscription refresh.
 */
internal object SelectedProfileResolver {

    fun <T> resolve(
        selectedGuid: String,
        candidateGuids: Iterable<String>,
        decode: (String) -> T?,
    ): Pair<String, T>? {
        decode(selectedGuid)?.let { return selectedGuid to it }

        return candidateGuids
            .asSequence()
            .filter { it != selectedGuid }
            .distinct()
            .mapNotNull { guid -> decode(guid)?.let { guid to it } }
            .firstOrNull()
    }
}
