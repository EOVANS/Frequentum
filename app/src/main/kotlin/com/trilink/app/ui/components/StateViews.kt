package com.trilink.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trilink.app.R
import com.trilink.app.error.RecoveryAction
import com.trilink.app.error.TriLinkError
import com.trilink.app.error.errorMessage
import com.trilink.app.error.recoveryLabel

@Composable
fun LoadingState(
    modifier: Modifier = Modifier,
    message: String = stringResource(R.string.state_loading),
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CircularProgressIndicator()
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun EmptyState(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (actionLabel != null && onAction != null) {
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

enum class BannerTone { INFO, WARNING, ERROR }

@Composable
fun InlineBanner(
    text: String,
    modifier: Modifier = Modifier,
    tone: BannerTone = BannerTone.INFO,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val container =
        when (tone) {
            BannerTone.INFO -> MaterialTheme.colorScheme.secondaryContainer
            BannerTone.WARNING -> MaterialTheme.colorScheme.tertiaryContainer
            BannerTone.ERROR -> MaterialTheme.colorScheme.errorContainer
        }
    val content =
        when (tone) {
            BannerTone.INFO -> MaterialTheme.colorScheme.onSecondaryContainer
            BannerTone.WARNING -> MaterialTheme.colorScheme.onTertiaryContainer
            BannerTone.ERROR -> MaterialTheme.colorScheme.onErrorContainer
        }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = container,
        contentColor = content,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (tone == BannerTone.ERROR) Icons.Outlined.Warning else Icons.Outlined.Info,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

@Composable
fun InlineBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun PermissionRequiredCard(
    error: TriLinkError,
    onAction: (RecoveryAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusCard(
        icon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
        title = stringResource(R.string.state_permission_title),
        message = errorMessage(error),
        error = error,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
fun FeatureUnavailableCard(
    error: TriLinkError,
    onAction: (RecoveryAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusCard(
        icon = { Icon(Icons.Outlined.Block, contentDescription = null) },
        title = stringResource(R.string.state_unavailable_title),
        message = errorMessage(error),
        error = error,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
fun RecoverableErrorCard(
    error: TriLinkError,
    onAction: (RecoveryAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusCard(
        icon = { Icon(Icons.Outlined.Warning, contentDescription = null) },
        title = stringResource(R.string.state_error_title),
        message = errorMessage(error),
        error = error,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
private fun StatusCard(
    icon: @Composable () -> Unit,
    title: String,
    message: String,
    error: TriLinkError,
    onAction: (RecoveryAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
                Spacer(Modifier.width(10.dp))
                Text(text = title, style = MaterialTheme.typography.titleMedium)
            }
            Text(text = message, style = MaterialTheme.typography.bodyMedium)
            RecoveryActionRow(error = error, onAction = onAction)
        }
    }
}

@Composable
fun RecoveryActionRow(
    error: TriLinkError,
    onAction: (RecoveryAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = recoveryLabel(error.action)
    if (label != null) {
        Row(modifier = modifier) {
            Button(onClick = { onAction(error.action) }) { Text(label) }
        }
    }
}

@Composable
fun FatalErrorScreen(
    error: TriLinkError,
    onAction: (RecoveryAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.state_fatal_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = errorMessage(error),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        RecoveryActionRow(error = error, onAction = onAction)
    }
}
