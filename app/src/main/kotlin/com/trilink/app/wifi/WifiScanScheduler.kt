package com.trilink.app.wifi

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.WifiManager
import android.os.SystemClock

sealed interface WifiScanRequest {
    data object Started : WifiScanRequest

    data class Throttled(
        val seconds: Int,
    ) : WifiScanRequest

    data object Failed : WifiScanRequest

    data object PermissionDenied : WifiScanRequest
}

/**
 * E1 exemption (AI_RULES R3.2): this is the ONLY class allowed to call
 * `WifiManager.startScan()`. Foreground throttle: 4 scans / 2 minutes with a
 * visible cooldown, matching the platform's own limit.
 */
class WifiScanScheduler(
    context: Context,
) {
    private val wifiManager = context.applicationContext.getSystemService(WifiManager::class.java)
    private val timestamps = ArrayDeque<Long>()

    @Suppress(
        "DEPRECATION",
        "MissingPermission",
    ) // E1: startScan has no public replacement (AI_RULES R3.2).
    fun requestScan(): WifiScanRequest {
        val manager = wifiManager ?: return WifiScanRequest.Failed
        val now = SystemClock.elapsedRealtime()
        while (timestamps.isNotEmpty() && now - timestamps.first() > WINDOW_MS) {
            timestamps.removeFirst()
        }
        if (timestamps.size >= MAX_SCANS) {
            val waitMs = timestamps.first() + WINDOW_MS - now
            return WifiScanRequest.Throttled((waitMs / 1000L).toInt().coerceAtLeast(1))
        }
        return try {
            if (manager.startScan()) {
                timestamps.addLast(now)
                WifiScanRequest.Started
            } else {
                WifiScanRequest.Throttled(20)
            }
        } catch (_: SecurityException) {
            WifiScanRequest.PermissionDenied
        } catch (_: Exception) {
            WifiScanRequest.Failed
        }
    }

    private companion object {
        const val MAX_SCANS = 4
        const val WINDOW_MS = 120_000L
    }
}
