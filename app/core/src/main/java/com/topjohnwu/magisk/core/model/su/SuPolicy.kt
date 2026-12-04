package com.topjohnwu.magisk.core.model.su

class SuPolicy(
    var uid: Int,
    var policy: Int = QUERY,
    var remain: Long = -1L,
    var logging: Boolean = true,
    var notification: Boolean = true,
) {
    companion object {
        const val QUERY = 0
        const val DENY = 1
        const val ALLOW = 2
        const val RESTRICT = 3
    }

    fun toMap(): MutableMap<String, Any> {
        // remain <= 0: forever (0) or once (-1); otherwise seconds from now
        val until = if (remain <= 0) remain else System.currentTimeMillis() / 1000 + remain
        return mutableMapOf(
            "uid" to uid,
            "policy" to policy,
            "until" to until,
            "logging" to logging,
            "notification" to notification
        )
    }
}
