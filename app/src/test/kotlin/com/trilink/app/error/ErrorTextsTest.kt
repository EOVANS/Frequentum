package com.trilink.app.error

import org.junit.Assert.assertNotEquals
import org.junit.Test

class ErrorTextsTest {
    private val contractCodes =
        listOf(
            "PERM_BLE_DENIED",
            "PERM_BLE_PERMANENT",
            "PERM_WIFI_DENIED",
            "PERM_LOCATION_DENIED",
            "PERM_LOCATION_PERMANENT",
            "PERM_NOTIFY_DENIED",
            "SYS_LOCATION_OFF",
            "SYS_PROMOTED_OFF",
            "SYS_NO_HARDWARE_BLE",
            "SYS_NO_HARDWARE_WIFI",
            "SYS_NO_HARDWARE_NFC",
            "BLE_DISABLED",
            "BLE_SCAN_FAILED",
            "BLE_SCAN_THROTTLED",
            "BLE_CONNECT_FAILED",
            "BLE_BOND_REQUIRED",
            "BLE_RSSI_UNAVAILABLE",
            "WIFI_DISABLED",
            "WIFI_NOT_CONNECTED",
            "WIFI_SCAN_THROTTLED",
            "WIFI_SCAN_EMPTY",
            "WIFI_SSID_REDACTED",
            "WIFI_INFO_UNAVAILABLE",
            "NFC_DISABLED",
            "NFC_TAG_LOST",
            "NFC_TAG_READ_ONLY",
            "NFC_TAG_TOO_SMALL",
            "NFC_NOT_NDEF",
            "NFC_FORMAT_REQUIRED",
            "NFC_WRITE_FAILED",
            "NFC_VERIFY_MISMATCH",
            "NFC_UNSUPPORTED_TECH",
            "CORE_LIBRARY_LOAD_FAILED",
            "CORE_PARSE_MALFORMED",
            "CORE_STORAGE_FAILED",
            "CORE_INVALID_INPUT",
        )

    @Test
    fun everyContractCodeHasItsOwnMessage() {
        val fallback = messageResFor("NOT_A_REAL_CODE")
        contractCodes.forEach { code ->
            assertNotEquals("missing wording for $code", fallback, messageResFor(code))
        }
    }
}
