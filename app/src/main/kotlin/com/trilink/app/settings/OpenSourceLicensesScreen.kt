package com.trilink.app.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.trilink.app.R
import com.trilink.app.ui.components.ExpressiveCard
import com.trilink.app.ui.components.ExpressiveScreen
import com.trilink.app.ui.components.ExpressiveSectionHeader

private data class LicenseNotice(@StringRes val name: Int, @StringRes val license: Int, val url: String)

private val licenseNotices = listOf(
    LicenseNotice(R.string.license_androidx, R.string.license_apache, "https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt"),
    LicenseNotice(R.string.license_coroutines, R.string.license_apache, "https://github.com/Kotlin/kotlinx.coroutines#license"),
    LicenseNotice(R.string.license_serialization, R.string.license_apache, "https://github.com/Kotlin/kotlinx.serialization/blob/master/LICENSE.txt"),
    LicenseNotice(R.string.license_jna, R.string.license_jna_terms, "https://github.com/java-native-access/jna#license"),
    LicenseNotice(R.string.license_uniffi, R.string.license_mpl, "https://github.com/mozilla/uniffi-rs/blob/main/LICENSE"),
    LicenseNotice(R.string.license_thiserror, R.string.license_dual_mit_apache, "https://github.com/dtolnay/thiserror#license"),
    LicenseNotice(R.string.license_rusqlite, R.string.license_mit, "https://github.com/rusqlite/rusqlite#license"),
    LicenseNotice(R.string.license_sqlite, R.string.license_public_domain, "https://www.sqlite.org/copyright.html"),
)

@Composable
internal fun OpenSourceLicensesScreen(onBack: () -> Unit) {
    ExpressiveScreen(title = stringResource(R.string.open_source_licenses), onBack = onBack) { insets ->
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(insets)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveCard(title = stringResource(R.string.license_project), icon = Icons.Outlined.Code) {
                LicenseLink(
                    text = stringResource(R.string.license_project_link),
                    url = "https://github.com/EOVANS/frequentum",
                )
                Text(
                    text = stringResource(R.string.license_project_status),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ExpressiveSectionHeader(
                title = stringResource(R.string.license_third_party),
                subtitle = stringResource(R.string.license_third_party_subtitle),
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    licenseNotices.forEachIndexed { index, notice ->
                        if (index > 0) HorizontalDivider()
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(stringResource(notice.name), style = MaterialTheme.typography.titleMedium)
                            LicenseLink(text = stringResource(notice.license), url = notice.url)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LicenseLink(text: String, url: String) {
    val linkStyle = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))
    Text(
        text = buildAnnotatedString { withLink(LinkAnnotation.Url(url, linkStyle)) { append(text) } },
        style = MaterialTheme.typography.bodyMedium,
    )
}
