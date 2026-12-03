package com.trilink.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trilink.app.R
import com.trilink.app.error.RecoveryAction
import com.trilink.app.error.TriLinkError

@Composable
fun TriLinkApp(viewModel: CoreViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val demoFailure by viewModel.demoError.collectAsStateWithLifecycle()

    MaterialTheme {
        Scaffold(modifier = Modifier.fillMaxSize()) { insets ->
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(insets)
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.p0_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = stringResource(R.string.p0_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                when (val current = state) {
                    CoreUiState.Loading -> {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.p0_loading))
                    }

                    is CoreUiState.Ready -> {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(stringResource(R.string.p0_core_version, current.version))
                            }
                        }
                        Button(onClick = viewModel::triggerDemoError) {
                            Text(stringResource(R.string.p0_demo_error))
                        }
                        demoFailure?.let { error ->
                            ErrorCard(error = error, onRetry = viewModel::triggerDemoError)
                        }
                    }

                    is CoreUiState.Fatal -> {
                        ErrorCard(error = current.error, onRetry = null)
                        TextButton(onClick = viewModel::load) {
                            Text(stringResource(R.string.p0_retry))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorCard(
    error: TriLinkError,
    onRetry: (() -> Unit)?,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.p0_error_code, error.code),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text =
                    stringResource(
                        errorMessageRes(error.code),
                        *error.formatArgs.toTypedArray(),
                    ),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (error.action is RecoveryAction.Retry && onRetry != null) {
                TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.p0_retry))
                }
            }
        }
    }
}

@StringRes
private fun errorMessageRes(code: String): Int =
    when (code) {
        "CORE_LIBRARY_LOAD_FAILED" -> R.string.error_core_library_load_failed
        "CORE_STORAGE_FAILED" -> R.string.error_core_storage_failed
        "CORE_PARSE_MALFORMED" -> R.string.error_core_parse_malformed
        "CORE_INVALID_INPUT" -> R.string.error_core_invalid_input
        "NFC_TAG_TOO_SMALL" -> R.string.error_nfc_tag_too_small
        else -> R.string.error_core_unknown
    }
