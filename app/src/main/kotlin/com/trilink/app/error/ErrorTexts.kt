package com.trilink.app.error

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.trilink.app.R

/** Single mapping from stable error codes to zh-CN string resources (R5). */
@StringRes
fun messageResFor(code: String): Int =
    when (code) {
        "PERM_BLE_DENIED" -> R.string.error_perm_ble_denied
        "PERM_BLE_PERMANENT" -> R.string.error_perm_ble_permanent
        "PERM_WIFI_DENIED" -> R.string.error_perm_wifi_denied
        "PERM_LOCATION_DENIED" -> R.string.error_perm_location_denied
        "PERM_LOCATION_PERMANENT" -> R.string.error_perm_location_permanent
        "PERM_NOTIFY_DENIED" -> R.string.error_perm_notify_denied
        "SYS_LOCATION_OFF" -> R.string.error_sys_location_off
        "SYS_PROMOTED_OFF" -> R.string.error_sys_promoted_off
        "SYS_NO_HARDWARE_BLE" -> R.string.error_sys_no_hardware_ble
        "SYS_NO_HARDWARE_WIFI" -> R.string.error_sys_no_hardware_wifi
        "SYS_NO_HARDWARE_NFC" -> R.string.error_sys_no_hardware_nfc
        "BLE_DISABLED" -> R.string.error_ble_disabled
        "BLE_SCAN_FAILED" -> R.string.error_ble_scan_failed
        "BLE_SCAN_THROTTLED" -> R.string.error_ble_scan_throttled
        "BLE_CONNECT_FAILED" -> R.string.error_ble_connect_failed
        "BLE_BOND_REQUIRED" -> R.string.error_ble_bond_required
        "BLE_RSSI_UNAVAILABLE" -> R.string.error_ble_rssi_unavailable
        "WIFI_DISABLED" -> R.string.error_wifi_disabled
        "WIFI_NOT_CONNECTED" -> R.string.error_wifi_not_connected
        "WIFI_SCAN_THROTTLED" -> R.string.error_wifi_scan_throttled
        "WIFI_SCAN_EMPTY" -> R.string.error_wifi_scan_empty
        "WIFI_SSID_REDACTED" -> R.string.error_wifi_ssid_redacted
        "WIFI_INFO_UNAVAILABLE" -> R.string.error_wifi_info_unavailable
        "NFC_DISABLED" -> R.string.error_nfc_disabled
        "NFC_TAG_LOST" -> R.string.error_nfc_tag_lost
        "NFC_TAG_READ_ONLY" -> R.string.error_nfc_tag_read_only
        "NFC_TAG_TOO_SMALL" -> R.string.error_nfc_tag_too_small
        "NFC_NOT_NDEF" -> R.string.error_nfc_not_ndef
        "NFC_FORMAT_REQUIRED" -> R.string.error_nfc_format_required
        "NFC_WRITE_FAILED" -> R.string.error_nfc_write_failed
        "NFC_VERIFY_MISMATCH" -> R.string.error_nfc_verify_mismatch
        "NFC_UNSUPPORTED_TECH" -> R.string.error_nfc_unsupported_tech
        "CORE_LIBRARY_LOAD_FAILED" -> R.string.error_core_library_load_failed
        "CORE_PARSE_MALFORMED" -> R.string.error_core_parse_malformed
        "CORE_STORAGE_FAILED" -> R.string.error_core_storage_failed
        "CORE_INVALID_INPUT" -> R.string.error_core_invalid_input
        else -> R.string.error_core_unknown
    }

@Composable
fun errorMessage(error: TriLinkError): String = stringResource(messageResFor(error.code), *error.formatArgs.toTypedArray())

@Composable
fun recoveryLabel(action: RecoveryAction): String? =
    when (action) {
        RecoveryAction.None -> null
        RecoveryAction.Retry -> stringResource(R.string.action_retry)
        is RecoveryAction.RetryAfter -> stringResource(R.string.action_retry)
        RecoveryAction.RequestEnable -> stringResource(R.string.action_enable)
        is RecoveryAction.OpenSettings -> stringResource(R.string.action_open_settings)
        is RecoveryAction.RequestPermission -> stringResource(R.string.action_grant)
        RecoveryAction.Reformat -> stringResource(R.string.action_format_and_continue)
        RecoveryAction.EditPayload -> stringResource(R.string.action_edit_payload)
    }
