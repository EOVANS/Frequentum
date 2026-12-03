package com.trilink.app.nfc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trilink.app.R
import com.trilink.app.error.ErrorDomain
import com.trilink.app.error.RecoveryAction
import com.trilink.app.error.TriLinkError
import com.trilink.app.error.errorMessage
import com.trilink.app.platform.findActivity
import com.trilink.app.platform.openSystemSettings
import com.trilink.app.ui.components.BannerTone
import com.trilink.app.ui.components.EmptyState
import com.trilink.app.ui.components.FeatureUnavailableCard
import com.trilink.app.ui.components.InlineBadge
import com.trilink.app.ui.components.InlineBanner
import com.trilink.app.ui.components.KeyValueRow
import com.trilink.app.ui.components.MonoText
import com.trilink.app.ui.components.SectionCard
import com.trilink.core.NdefRecord

@Composable
fun NfcScreen(viewModel: NfcViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, state.available, state.enabled) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        viewModel.refreshHardware()
                        if (activity != null) viewModel.attachReader(activity)
                    }

                    Lifecycle.Event.ON_PAUSE -> {
                        if (activity != null) viewModel.detachReader(activity)
                    }

                    else -> {
                        Unit
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && activity != null) {
            viewModel.attachReader(activity)
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (activity != null) viewModel.detachReader(activity)
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            !state.available -> {
                FeatureUnavailableCard(
                    error = TriLinkError("SYS_NO_HARDWARE_NFC", ErrorDomain.SYS, false, RecoveryAction.None),
                    onAction = {},
                )
            }

            !state.enabled -> {
                FeatureUnavailableCard(
                    error =
                        TriLinkError(
                            "NFC_DISABLED",
                            ErrorDomain.NFC,
                            true,
                            RecoveryAction.OpenSettings(com.trilink.app.error.SettingsTarget.NFC),
                        ),
                    onAction = { openSystemSettings(context, com.trilink.app.error.SettingsTarget.NFC) },
                )
            }

            else -> {
                ReaderStatusCard(reading = state.reading)
                state.error?.let { error ->
                    InlineBanner(
                        text = errorMessage(error),
                        tone = BannerTone.ERROR,
                        actionLabel = stringResource(R.string.action_dismiss),
                        onAction = viewModel::clearError,
                    )
                }
                WriteStageSection(state = state, viewModel = viewModel)
                state.tag?.let { tag -> TagDetail(tag = tag) }
                if (state.tag == null && state.writeStage is NfcWriteStage.Idle) {
                    EmptyState(
                        title = stringResource(R.string.nfc_empty_title),
                        subtitle = stringResource(R.string.nfc_empty_subtitle),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderStatusCard(reading: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            if (reading) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Outlined.Nfc, contentDescription = null, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.nfc_reader_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text =
                        stringResource(
                            if (reading) R.string.nfc_reader_reading else R.string.nfc_reader_hint,
                        ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun WriteStageSection(
    state: NfcUiState,
    viewModel: NfcViewModel,
) {
    when (val stage = state.writeStage) {
        NfcWriteStage.Idle -> {
            WriteComposer(onWrite = viewModel::beginWrite)
        }

        is NfcWriteStage.WaitingForTag -> {
            SectionCard(title = stringResource(R.string.nfc_write_waiting_title)) {
                Text(
                    text = stringResource(R.string.nfc_write_waiting_body, payloadLabel(stage.payload)),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = viewModel::cancelWrite) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        }

        NfcWriteStage.Writing, NfcWriteStage.Verifying -> {
            SectionCard(title = stringResource(R.string.nfc_write_in_progress)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text =
                            stringResource(
                                if (state.writeStage is NfcWriteStage.Verifying) {
                                    R.string.nfc_write_verifying
                                } else {
                                    R.string.nfc_write_writing
                                },
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    text = stringResource(R.string.nfc_write_keep_tag),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        is NfcWriteStage.Success -> {
            SectionCard(title = stringResource(R.string.nfc_write_success_title)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.nfc_write_success_body, stage.bytes),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Button(onClick = viewModel::dismissWriteResult) {
                    Text(stringResource(R.string.action_done))
                }
            }
        }

        is NfcWriteStage.Failed -> {
            SectionCard(title = stringResource(R.string.nfc_write_failed_title)) {
                InlineBanner(
                    text = errorMessage(stage.error),
                    tone = BannerTone.ERROR,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (stage.payload != null) {
                        Button(onClick = viewModel::retryWrite) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                    FilledTonalButton(onClick = viewModel::cancelWrite) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun WriteComposer(onWrite: (NfcWritePayload) -> Unit) {
    var kind by rememberSaveable { mutableIntStateOf(0) }
    var text by rememberSaveable { mutableStateOf("") }
    var language by rememberSaveable { mutableStateOf("zh") }
    var utf16 by rememberSaveable { mutableStateOf(false) }
    var uri by rememberSaveable { mutableStateOf("https://") }
    var mime by rememberSaveable { mutableStateOf("text/plain") }
    var mimeContent by rememberSaveable { mutableStateOf("") }
    var showEraseConfirm by remember { mutableStateOf(false) }

    val payload: NfcWritePayload? =
        when (kind) {
            0 -> if (text.isNotBlank()) NfcWritePayload.Text(text, language.ifBlank { "en" }, utf16) else null
            1 -> if (uri.length > 8) NfcWritePayload.Uri(uri) else null
            else -> if (mimeContent.isNotBlank() && mime.contains("/")) NfcWritePayload.Mime(mime, mimeContent) else null
        }

    SectionCard(title = stringResource(R.string.nfc_write_title)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = kind == 0, onClick = { kind = 0 }, label = { Text(stringResource(R.string.nfc_write_kind_text)) })
            FilterChip(selected = kind == 1, onClick = { kind = 1 }, label = { Text(stringResource(R.string.nfc_write_kind_uri)) })
            FilterChip(selected = kind == 2, onClick = { kind = 2 }, label = { Text(stringResource(R.string.nfc_write_kind_mime)) })
        }
        when (kind) {
            0 -> {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.nfc_write_text_field)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = language,
                        onValueChange = { language = it.take(8) },
                        label = { Text(stringResource(R.string.nfc_write_language)) },
                        modifier = Modifier.width(120.dp),
                        singleLine = true,
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(stringResource(R.string.nfc_write_utf16), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.width(6.dp))
                    Switch(checked = utf16, onCheckedChange = { utf16 = it })
                }
            }

            1 -> {
                OutlinedTextField(
                    value = uri,
                    onValueChange = { uri = it },
                    label = { Text(stringResource(R.string.nfc_write_uri_field)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }

            else -> {
                OutlinedTextField(
                    value = mime,
                    onValueChange = { mime = it },
                    label = { Text(stringResource(R.string.nfc_write_mime_field)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = mimeContent,
                    onValueChange = { mimeContent = it },
                    label = { Text(stringResource(R.string.nfc_write_content_field)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { payload?.let(onWrite) },
                enabled = payload != null,
            ) {
                Text(stringResource(R.string.nfc_write_button))
            }
            FilledTonalButton(onClick = { showEraseConfirm = true }) {
                Text(stringResource(R.string.nfc_erase_button))
            }
        }
        Text(
            text = stringResource(R.string.nfc_write_capacity_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showEraseConfirm) {
        AlertDialog(
            onDismissRequest = { showEraseConfirm = false },
            title = { Text(stringResource(R.string.nfc_erase_confirm_title)) },
            text = { Text(stringResource(R.string.nfc_erase_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEraseConfirm = false
                        onWrite(NfcWritePayload.Erase)
                    },
                ) {
                    Text(stringResource(R.string.nfc_erase_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEraseConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun TagDetail(tag: NfcTagInfo) {
    var expandRaw by remember { mutableStateOf(false) }
    SectionCard(title = stringResource(R.string.nfc_tag_title)) {
        KeyValueRow(stringResource(R.string.nfc_tag_uid), tag.uid, mono = true)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tag.techList.forEach { tech -> InlineBadge(tech) }
        }
        KeyValueRow(
            stringResource(R.string.nfc_tag_ndef),
            when {
                tag.hasNdef -> stringResource(R.string.nfc_tag_ndef_yes)
                tag.hasNdefFormatable -> stringResource(R.string.nfc_tag_ndef_formatable)
                else -> stringResource(R.string.nfc_tag_ndef_no)
            },
        )
        tag.maxSizeBytes?.let { KeyValueRow(stringResource(R.string.nfc_tag_capacity), "$it B", mono = true) }
        tag.writable?.let {
            KeyValueRow(
                stringResource(R.string.nfc_tag_writable),
                stringResource(if (it) R.string.nfc_tag_writable_yes else R.string.nfc_tag_writable_no),
            )
        }
        tag.extras.forEach { (label, value) ->
            KeyValueRow(label, value, mono = true)
        }

        if (!tag.hasNdef && !tag.hasNdefFormatable) {
            InlineBanner(text = stringResource(R.string.error_nfc_not_ndef), tone = BannerTone.WARNING)
        }
        if (tag.hasNdefFormatable) {
            InlineBanner(text = stringResource(R.string.error_nfc_format_required), tone = BannerTone.INFO)
        }
    }

    if (tag.message != null) {
        SectionCard(title = stringResource(R.string.nfc_records_title)) {
            tag.message.records.forEachIndexed { index, record ->
                Text(
                    text = stringResource(R.string.nfc_record_index, index + 1) + " · " + recordKindLabel(record),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(record.content, style = MaterialTheme.typography.bodyMedium)
                MonoText(record.payloadHex)
                if (record.nested.isNotEmpty()) {
                    record.nested.forEach { nested ->
                        Text(
                            text = "↳ " + recordKindLabel(nested) + ": " + nested.content,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    } else if (tag.hasNdef) {
        EmptyState(
            title = stringResource(R.string.nfc_no_ndef_content_title),
            subtitle = stringResource(R.string.nfc_no_ndef_content_subtitle),
        )
    }

    if (tag.rawHex != null) {
        SectionCard(title = stringResource(R.string.nfc_raw_title)) {
            TextButton(onClick = { expandRaw = !expandRaw }) {
                Text(
                    stringResource(
                        if (expandRaw) R.string.action_hide_raw else R.string.action_show_raw,
                    ),
                )
            }
            if (expandRaw) {
                MonoText(tag.rawHex, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun recordKindLabel(record: NdefRecord): String =
    when (record.kind) {
        "text" -> stringResource(R.string.nfc_record_kind_text)
        "uri" -> stringResource(R.string.nfc_record_kind_uri)
        "mime" -> stringResource(R.string.nfc_record_kind_mime)
        "smart_poster" -> stringResource(R.string.nfc_record_kind_smart_poster)
        "external" -> stringResource(R.string.nfc_record_kind_external)
        "absolute_uri" -> stringResource(R.string.nfc_record_kind_absolute_uri)
        "empty" -> stringResource(R.string.nfc_record_kind_empty)
        "well_known" -> stringResource(R.string.nfc_record_kind_well_known)
        else -> stringResource(R.string.nfc_record_kind_unknown)
    }

@Composable
private fun payloadLabel(payload: NfcWritePayload): String =
    when (payload) {
        is NfcWritePayload.Text -> stringResource(R.string.nfc_write_kind_text)
        is NfcWritePayload.Uri -> stringResource(R.string.nfc_write_kind_uri)
        is NfcWritePayload.Mime -> payload.mime
        NfcWritePayload.Erase -> stringResource(R.string.nfc_erase_button)
    }
