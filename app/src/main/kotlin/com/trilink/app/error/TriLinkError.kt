package com.trilink.app.error

/** Kotlin-side error model defined by docs/error-contract.md §2.2. */
data class TriLinkError(
    val code: String,
    val domain: ErrorDomain,
    val recoverable: Boolean,
    val action: RecoveryAction,
    val debugDetail: String? = null,
    val formatArgs: List<Any> = emptyList(),
)

enum class ErrorDomain { PERM, SYS, BLE, WIFI, NFC, CORE }

sealed interface RecoveryAction {
    data object None : RecoveryAction

    data object Retry : RecoveryAction

    data class RetryAfter(
        val cooldownSeconds: Int,
    ) : RecoveryAction

    data object RequestEnable : RecoveryAction

    data class OpenSettings(
        val target: SettingsTarget,
    ) : RecoveryAction

    data class RequestPermission(
        val permission: String,
    ) : RecoveryAction

    data object Reformat : RecoveryAction

    data object EditPayload : RecoveryAction
}

enum class SettingsTarget { APP, LOCATION, NFC, INTERNET_PANEL, NOTIFICATIONS, PROMOTED }
