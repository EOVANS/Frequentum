package com.trilink.app.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.trilink.app.R
import com.trilink.app.ui.components.ExpressiveLabelChip
import com.trilink.app.ui.components.ExpressiveScreen
import com.trilink.app.ui.components.ExpressiveSectionHeader

@Composable
internal fun DeveloperScreen(onBack: () -> Unit) {
    ExpressiveScreen(title = stringResource(R.string.developer_title), onBack = onBack) { insets ->
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(insets)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.developer_avatar),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(80.dp).clip(CircleShape),
                    )
                    Text(stringResource(R.string.developer_owner_name), style = MaterialTheme.typography.headlineSmall)
                    ExpressiveLabelChip(text = stringResource(R.string.developer_king))
                }
            }
            ExpressiveSectionHeader(title = stringResource(R.string.developer_team))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    DeveloperCredit(
                        R.drawable.brand_openai,
                        R.string.developer_sol,
                        R.string.developer_senior,
                        R.string.developer_openai,
                    )
                    HorizontalDivider()
                    DeveloperCredit(
                        R.drawable.brand_alibabacloud,
                        R.string.developer_qwen,
                        R.string.developer_planner,
                        R.string.developer_alibaba,
                    )
                    HorizontalDivider()
                    DeveloperCredit(
                        R.drawable.brand_deepseek,
                        R.string.developer_deepseek,
                        R.string.developer_native,
                        R.string.developer_deepseek_company,
                    )
                }
            }
        }
    }
}

@Composable
private fun DeveloperCredit(logo: Int, name: Int, role: Int, company: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(painterResource(logo), contentDescription = null, modifier = Modifier.size(26.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stringResource(name), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(role),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.developer_from, stringResource(company)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
