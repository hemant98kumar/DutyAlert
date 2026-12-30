package com.dutyalert.app.util

import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Tracks the most recent notification arriving from a configured target WhatsApp group
 * so newly saved media files can be correlated within the configured time window.
 */
object NotificationWindowTracker {
    private val lastGroupTimestamp = AtomicLong(0L)
    private val lastGroupName = AtomicReference("")

    fun recordTargetGroupNotification(groupName: String, timestamp: Long = System.currentTimeMillis()) {
        lastGroupName.set(groupName)
        lastGroupTimestamp.set(timestamp)
    }

    fun getActiveGroupIfWithinWindow(windowMinutes: Int, now: Long = System.currentTimeMillis()): String? {
        val last = lastGroupTimestamp.get()
        if (last == 0L) return null
        val windowMs = windowMinutes * 60_000L
        return if (now - last <= windowMs) lastGroupName.get() else null
    }
}
