package com.trilink.app.nfc

import android.app.Application
import android.nfc.Tag
import android.nfc.TagLostException
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.trilink.app.TriLinkApplication
import com.trilink.app.error.ErrorDomain
import com.trilink.app.error.ErrorMapper
import com.trilink.app.error.RecoveryAction
import com.trilink.app.error.TriLinkError
import com.trilink.core.CoreException
import com.trilink.core.NdefMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import android.nfc.NdefMessage as PlatformNdefMessage

sealed interface NfcWritePayload {
    data class Text(
        val text: String,
        val language: String,
        val utf16: Boolean,
    ) : NfcWritePayload

    data class Uri(
        val uri: String,
    ) : NfcWritePayload

    data class Mime(
        val mime: String,
        val content: String,
    ) : NfcWritePayload

    data object Erase : NfcWritePayload
}

sealed interface NfcWriteStage {
    data object Idle : NfcWriteStage

    data class WaitingForTag(
        val payload: NfcWritePayload,
        val encoded: ByteArray,
    ) : NfcWriteStage

    data object Writing : NfcWriteStage

    data object Verifying : NfcWriteStage

    data class Success(
        val bytes: Int,
    ) : NfcWriteStage

    data class Failed(
        val error: TriLinkError,
        val payload: NfcWritePayload?,
        val encoded: ByteArray?,
    ) : NfcWriteStage
}

data class NfcTagInfo(
    val uid: String,
    val techList: List<String>,
    val hasNdef: Boolean,
    val hasNdefFormatable: Boolean,
    val maxSizeBytes: Int?,
    val writable: Boolean?,
    val message: NdefMessage?,
    val rawHex: String?,
    val extras: List<Pair<String, String>>,
)

data class NfcUiState(
    val available: Boolean = true,
    val enabled: Boolean = false,
    val reading: Boolean = false,
    val tag: NfcTagInfo? = null,
    val error: TriLinkError? = null,
    val writeStage: NfcWriteStage = NfcWriteStage.Idle,
)

class NfcViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val container = (application as TriLinkApplication).container
    private val platform = container.nfc
    private val core = container.core
    private val notifier = WriteNotifier(application)

    private fun string(
        id: Int,
        vararg args: Any,
    ): String = getApplication<Application>().getString(id, *args)

    private val _state = MutableStateFlow(NfcUiState())
    val state = _state.asStateFlow()

    init {
        refreshHardware()
    }

    fun refreshHardware() {
        _state.update {
            it.copy(
                available = platform.isAvailable,
                enabled = platform.isEnabled,
            )
        }
    }

    fun attachReader(activity: android.app.Activity) {
        platform.enableReaderMode(activity) { tag -> onTag(tag) }
    }

    fun detachReader(activity: android.app.Activity) {
        platform.disableReaderMode(activity)
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun onTag(tag: Tag) {
        when (val stage = _state.value.writeStage) {
            is NfcWriteStage.WaitingForTag -> writeTag(tag, stage)
            else -> readTag(tag)
        }
    }

    private fun readTag(tag: Tag) {
        viewModelScope.launch {
            _state.update { it.copy(reading = true, error = null) }
            val result =
                runCatching {
                    withContext(Dispatchers.IO) { readTagInfo(tag) }
                }
            val info = result.getOrNull()
            val error =
                result.exceptionOrNull()?.let { throwable ->
                    if (throwable is TagLostException || throwable is IOException) {
                        tagLost()
                    } else {
                        ErrorMapper.from(throwable)
                    }
                }
            _state.update { it.copy(reading = false, tag = info ?: it.tag, error = error) }
            if (info != null) {
                runCatching {
                    core.addHistory(
                        kind = "nfc",
                        title = string(com.trilink.app.R.string.nfc_history_read_title),
                        subtitle =
                            string(
                                com.trilink.app.R.string.nfc_history_read_subtitle,
                                info.uid.takeLast(4),
                                info.techList.firstOrNull() ?: "—",
                            ),
                    )
                }
            }
        }
    }

    private suspend fun readTagInfo(tag: Tag): NfcTagInfo =
        withContext(Dispatchers.IO) {
            val tech = tag.techList.map { it.substringAfterLast('.') }
            val uid = tag.id?.joinToString(":") { "%02X".format(it) } ?: "—"
            val extras = mutableListOf<Pair<String, String>>()
            var maxSize: Int? = null
            var writable: Boolean? = null
            var message: NdefMessage? = null
            var rawHex: String? = null

            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.connect()
                try {
                    maxSize = ndef.maxSize
                    writable = ndef.isWritable
                    val platformMessage = ndef.ndefMessage ?: ndef.cachedNdefMessage
                    if (platformMessage != null) {
                        val bytes = platformMessage.toByteArray()
                        rawHex = bytes.joinToString(" ") { "%02X".format(it) }
                        message = core.ndefDecode(bytes)
                    }
                } finally {
                    runCatching { ndef.close() }
                }
            }

            val formatable = ndef == null && NdefFormatable.get(tag) != null

            if (tech.contains("NfcA")) {
                runCatching {
                    val nfcA = NfcA.get(tag) ?: return@runCatching
                    nfcA.connect()
                    try {
                        extras += "ATQA" to (nfcA.atqa?.joinToString(" ") { "%02X".format(it) } ?: "—")
                        extras += "SAK" to "%02X".format(nfcA.sak)
                    } finally {
                        runCatching { nfcA.close() }
                    }
                }
            }
            if (tech.contains("MifareClassic")) {
                runCatching {
                    val classic = MifareClassic.get(tag) ?: return@runCatching
                    classic.connect()
                    try {
                        extras += "MifareClassic" to
                            "${mifareTypeName(classic.type)} · ${classic.size} B · ${classic.sectorCount} sectors"
                    } finally {
                        runCatching { classic.close() }
                    }
                }
            }
            if (tech.contains("MifareUltralight")) {
                runCatching {
                    val ultralight = MifareUltralight.get(tag) ?: return@runCatching
                    extras += "MifareUltralight" to mifareUltralightName(ultralight.type)
                }
            }

            NfcTagInfo(
                uid = uid,
                techList = tech,
                hasNdef = ndef != null,
                hasNdefFormatable = formatable,
                maxSizeBytes = maxSize,
                writable = writable,
                message = message,
                rawHex = rawHex,
                extras = extras,
            )
        }

    private fun mifareTypeName(type: Int): String =
        when (type) {
            MifareClassic.TYPE_CLASSIC -> "Classic"
            MifareClassic.TYPE_PLUS -> "Plus"
            MifareClassic.TYPE_PRO -> "Pro"
            else -> "Unknown"
        }

    private fun mifareUltralightName(type: Int): String =
        when (type) {
            MifareUltralight.TYPE_ULTRALIGHT -> "Ultralight"
            MifareUltralight.TYPE_ULTRALIGHT_C -> "Ultralight C"
            else -> "Unknown"
        }

    fun beginWrite(payload: NfcWritePayload) {
        viewModelScope.launch {
            val encoded =
                runCatching { withContext(Dispatchers.IO) { encode(payload) } }
                    .getOrElse { throwable ->
                        _state.update {
                            it.copy(
                                writeStage = NfcWriteStage.Failed(ErrorMapper.from(throwable), payload, null),
                            )
                        }
                        return@launch
                    }
            _state.update {
                it.copy(
                    writeStage = NfcWriteStage.WaitingForTag(payload, encoded),
                    error = null,
                )
            }
        }
    }

    private suspend fun encode(payload: NfcWritePayload): ByteArray =
        when (payload) {
            is NfcWritePayload.Text -> core.ndefEncodeText(payload.text, payload.language, payload.utf16)
            is NfcWritePayload.Uri -> core.ndefEncodeUri(payload.uri)
            is NfcWritePayload.Mime -> core.ndefEncodeMime(payload.mime, payload.content.toByteArray())
            NfcWritePayload.Erase -> core.ndefEmptyMessage()
        }

    private fun writeTag(
        tag: Tag,
        waiting: NfcWriteStage.WaitingForTag,
    ) {
        viewModelScope.launch {
            _state.update { it.copy(writeStage = NfcWriteStage.Writing, error = null) }
            notifier.start()
            try {
                withContext(Dispatchers.IO) { performWrite(tag, waiting) }
            } finally {
                notifier.stop()
            }
        }
    }

    private suspend fun performWrite(
        tag: Tag,
        waiting: NfcWriteStage.WaitingForTag,
    ) {
        val expected = waiting.encoded
        val payload = waiting.payload
        val ndef = Ndef.get(tag)
        try {
            if (ndef != null) {
                ndef.connect()
                try {
                    if (!ndef.isWritable) {
                        fail("NFC_TAG_READ_ONLY", RecoveryAction.None, payload, expected)
                        return
                    }
                    runCatching { core.ndefCheckCapacity(expected.size, ndef.maxSize) }
                        .onFailure { throwable ->
                            if (throwable is CoreException.NdefTooLarge) {
                                fail(
                                    code = "NFC_TAG_TOO_SMALL",
                                    action = RecoveryAction.EditPayload,
                                    payload = payload,
                                    encoded = expected,
                                    args =
                                        listOf(
                                            throwable.needBytes.toLong(),
                                            throwable.capacityBytes.toLong(),
                                        ),
                                )
                            } else {
                                fail("NFC_WRITE_FAILED", RecoveryAction.Retry, payload, expected)
                            }
                        }
                    if (_state.value.writeStage is NfcWriteStage.Failed) return

                    ndef.writeNdefMessage(PlatformNdefMessage(expected))
                    _state.update { it.copy(writeStage = NfcWriteStage.Verifying) }
                    val readBack = runCatching { ndef.ndefMessage?.toByteArray() }.getOrNull()
                    val verified =
                        if (payload is NfcWritePayload.Erase) {
                            readBack == null || readBack.contentEquals(expected)
                        } else {
                            readBack?.contentEquals(expected) == true
                        }
                    if (!verified) {
                        fail("NFC_VERIFY_MISMATCH", RecoveryAction.Retry, payload, expected)
                        return
                    }
                } finally {
                    runCatching { ndef.close() }
                }
            } else {
                val formatable = NdefFormatable.get(tag)
                if (formatable == null) {
                    fail("NFC_NOT_NDEF", RecoveryAction.None, payload, expected)
                    return
                }
                formatable.connect()
                try {
                    formatable.format(PlatformNdefMessage(expected))
                } finally {
                    runCatching { formatable.close() }
                }
            }

            _state.update { it.copy(writeStage = NfcWriteStage.Success(expected.size)) }
            runCatching {
                core.addHistory(
                    kind = "nfc",
                    title = string(com.trilink.app.R.string.nfc_history_write_title),
                    subtitle = "${payloadLabel(payload)} · ${expected.size} B",
                )
            }.onFailure { throwable ->
                android.util.Log.w("NfcViewModel", "history write failed", throwable)
            }
        } catch (_: TagLostException) {
            fail("NFC_TAG_LOST", RecoveryAction.Retry, payload, expected)
        } catch (_: IOException) {
            fail("NFC_WRITE_FAILED", RecoveryAction.Retry, payload, expected)
        } catch (throwable: Throwable) {
            val mapped = ErrorMapper.from(throwable)
            _state.update {
                it.copy(writeStage = NfcWriteStage.Failed(mapped, payload, expected))
            }
        }
    }

    private fun payloadLabel(payload: NfcWritePayload): String =
        when (payload) {
            is NfcWritePayload.Text -> string(com.trilink.app.R.string.nfc_payload_text)
            is NfcWritePayload.Uri -> string(com.trilink.app.R.string.nfc_payload_uri)
            is NfcWritePayload.Mime -> payload.mime
            NfcWritePayload.Erase -> string(com.trilink.app.R.string.nfc_payload_erase)
        }

    private fun fail(
        code: String,
        action: RecoveryAction,
        payload: NfcWritePayload?,
        encoded: ByteArray?,
        args: List<Any> = emptyList(),
    ) {
        val error =
            TriLinkError(
                code = code,
                domain = ErrorDomain.NFC,
                recoverable = action != RecoveryAction.None,
                action = action,
                formatArgs = args,
            )
        _state.update { it.copy(writeStage = NfcWriteStage.Failed(error, payload, encoded)) }
    }

    fun retryWrite() {
        val stage = _state.value.writeStage
        if (stage is NfcWriteStage.Failed && stage.payload != null && stage.encoded != null) {
            _state.update {
                it.copy(writeStage = NfcWriteStage.WaitingForTag(stage.payload, stage.encoded))
            }
        }
    }

    fun cancelWrite() {
        when (_state.value.writeStage) {
            NfcWriteStage.Writing, NfcWriteStage.Verifying -> Unit
            else -> _state.update { it.copy(writeStage = NfcWriteStage.Idle) }
        }
    }

    fun dismissWriteResult() {
        when (_state.value.writeStage) {
            NfcWriteStage.Writing, NfcWriteStage.Verifying, is NfcWriteStage.WaitingForTag -> Unit
            else -> _state.update { it.copy(writeStage = NfcWriteStage.Idle) }
        }
    }

    fun clearTag() {
        _state.update { it.copy(tag = null) }
    }

    private fun tagLost() =
        TriLinkError(
            code = "NFC_TAG_LOST",
            domain = ErrorDomain.NFC,
            recoverable = true,
            action = RecoveryAction.Retry,
        )
}
