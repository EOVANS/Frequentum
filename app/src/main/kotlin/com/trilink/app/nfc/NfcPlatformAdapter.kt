package com.trilink.app.nfc

import android.app.Activity
import android.content.Context
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle

/**
 * Reader-mode only (AI_RULES R3.1 forbids enableForegroundDispatch).
 * NDEF capability is derived from Tag.getTechList(), never from a
 * non-existent FLAG_READER_NDEF.
 */
class NfcPlatformAdapter(
    context: Context,
) {
    private val appContext = context.applicationContext
    val adapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(appContext)

    val isAvailable: Boolean
        get() = adapter != null

    val isEnabled: Boolean
        get() = runCatching { adapter?.isEnabled == true }.getOrDefault(false)

    fun enableReaderMode(
        activity: Activity,
        onTag: (Tag) -> Unit,
    ) {
        val nfc = adapter ?: return
        val flags =
            NfcAdapter.FLAG_READER_NFC_A or
                NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_NFC_F or
                NfcAdapter.FLAG_READER_NFC_V
        val extras =
            Bundle().apply {
                putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 500)
            }
        runCatching {
            nfc.enableReaderMode(activity, { tag -> onTag(tag) }, flags, extras)
        }
    }

    fun disableReaderMode(activity: Activity) {
        runCatching { adapter?.disableReaderMode(activity) }
    }
}
