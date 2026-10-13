package com.v2ray.ang.ui.main

/** Display-only filter: server identity and persisted ordering are never changed. */
enum class OperatorFilter(private val marker: String?) {
    ALL(null),
    MCI("همراه اول"),
    IRANCELL("ایرانسل"),
    ALL_OPERATORS("همه اپراتورها");

    fun matches(remarks: String): Boolean {
        if (marker == null) return true
        val normalized = remarks.replace('ي', 'ی').replace('ك', 'ک')
            .replace(Regex("[_\\s\\u200c\\u200d]+"), " ")
        return normalized.contains(marker)
    }
}
