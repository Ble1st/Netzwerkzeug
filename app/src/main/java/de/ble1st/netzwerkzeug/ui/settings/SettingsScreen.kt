package de.ble1st.netzwerkzeug.ui.settings

import android.app.Activity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.BuildConfig
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.ui.appViewModel

/**
 * Einstellungen der App: Sprache (Deutsch/Englisch/System), Design (System/Hell/Dunkel),
 * Über die App mit Version und Datenschutz-Hinweis sowie der Lizenz-Bildschirm. Die Optik des
 * Dokumentenscanners (OCR-Sprache) bleibt bewusst im Scanner selbst.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenLizenzen: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = appViewModel(),
) {
    val language by viewModel.language.collectAsState()
    val theme by viewModel.theme.collectAsState()
    val context = LocalContext.current

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            SectionTitle(stringResource(R.string.settings_section_appearance))

            ChoiceRow(
                label = stringResource(R.string.settings_language_system),
                selected = language == AppLanguage.SYSTEM,
            ) {
                viewModel.setLanguage(AppLanguage.SYSTEM)
                context.recreateActivity()
            }
            ChoiceRow(
                label = stringResource(R.string.settings_language_german),
                selected = language == AppLanguage.GERMAN,
            ) {
                viewModel.setLanguage(AppLanguage.GERMAN)
                context.recreateActivity()
            }
            ChoiceRow(
                label = stringResource(R.string.settings_language_english),
                selected = language == AppLanguage.ENGLISH,
            ) {
                viewModel.setLanguage(AppLanguage.ENGLISH)
                context.recreateActivity()
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SubTitle(stringResource(R.string.settings_theme))

            ChoiceRow(
                label = stringResource(R.string.settings_theme_system),
                selected = theme == AppThemeMode.SYSTEM,
            ) {
                viewModel.setTheme(AppThemeMode.SYSTEM)
                context.recreateActivity()
            }
            ChoiceRow(
                label = stringResource(R.string.settings_theme_light),
                selected = theme == AppThemeMode.LIGHT,
            ) {
                viewModel.setTheme(AppThemeMode.LIGHT)
                context.recreateActivity()
            }
            ChoiceRow(
                label = stringResource(R.string.settings_theme_dark),
                selected = theme == AppThemeMode.DARK,
            ) {
                viewModel.setTheme(AppThemeMode.DARK)
                context.recreateActivity()
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SectionTitle(stringResource(R.string.settings_section_info))
            Text(
                text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                modifier = Modifier.padding(vertical = 4.dp),
            )
            Text(
                text = stringResource(R.string.settings_privacy_body),
                modifier = Modifier.padding(vertical = 4.dp),
            )
            TextButton(
                onClick = onOpenLizenzen,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.lizenzen_title))
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

@Composable
private fun SubTitle(text: String) {
    Text(text = text, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 4.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text = label, modifier = Modifier.padding(top = 12.dp, start = 8.dp))
    }
}

private fun android.content.Context.recreateActivity() {
    (this as? Activity)?.recreate()
}
