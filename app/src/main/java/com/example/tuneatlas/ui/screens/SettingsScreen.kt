package com.example.tuneatlas.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.tuneatlas.data.preferences.TuneAtlasSettings
import com.example.tuneatlas.domain.model.AiProviderConfig
import com.example.tuneatlas.domain.model.AiProviderType
import com.example.tuneatlas.domain.model.AppLanguageMode
import com.example.tuneatlas.domain.model.ThemeMode
import com.example.ui.theme.HealthGood
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: TuneAtlasSettings,
    hasAcoustIdKey: Boolean,
    acoustIdKeyHint: String?,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetLanguageMode: (AppLanguageMode) -> Unit,
    onSetPrioritizeDbs: (Boolean) -> Unit,
    onSetAutoLyrics: (Boolean) -> Unit,
    onSetAutoArtwork: (Boolean) -> Unit,
    onSelectActiveAiProvider: (String) -> Unit,
    onSaveAiProvider: (AiProviderConfig, String?) -> Unit,
    onClearProviderKey: (String) -> Unit,
    onDeleteAiProvider: (String) -> Unit,
    onSaveAcoustIdKey: (String) -> Unit,
    onClearAcoustIdKey: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingProvider by remember { mutableStateOf<AiProviderConfig?>(null) }
    var acoustIdDraft by remember { mutableStateOf("") }
    val isRtlActive = booleanResource(R.bool.is_rtl)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Appearance & Language
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.settings_appearance_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.settings_theme_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(stringResource(mode.labelRes)) },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.settings_language_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val directionText = if (isRtlActive) {
                        stringResource(R.string.settings_direction_rtl)
                    } else {
                        stringResource(R.string.settings_direction_ltr)
                    }
                    Text(
                        text = stringResource(R.string.settings_direction_active, directionText),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        AppLanguageMode.entries.forEach { lang ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                RadioButton(
                                    selected = settings.languageMode == lang,
                                    onClick = { onSetLanguageMode(lang) },
                                    modifier = Modifier.testTag("lang_radio_${lang.name.lowercase()}")
                                )
                                Text(stringResource(lang.labelRes), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        // Database-First Pipeline & AcoustID
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.settings_id_priority_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingSwitchRow(
                        title = stringResource(R.string.settings_prioritize_dbs_title),
                        subtitle = stringResource(R.string.settings_prioritize_dbs_sub),
                        checked = settings.prioritizeMusicDatabases,
                        onCheckedChange = onSetPrioritizeDbs
                    )
                    SettingSwitchRow(
                        title = stringResource(R.string.settings_auto_lyrics_title),
                        subtitle = stringResource(R.string.settings_auto_lyrics_sub),
                        checked = settings.autoFetchLyricsOnLookup,
                        onCheckedChange = onSetAutoLyrics
                    )
                    SettingSwitchRow(
                        title = stringResource(R.string.settings_auto_artwork_title),
                        subtitle = stringResource(R.string.settings_auto_artwork_sub),
                        checked = settings.autoFetchArtworkOnLookup,
                        onCheckedChange = onSetAutoArtwork
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.width(6.dp))
                        val encryptedFallback = stringResource(R.string.settings_provider_encrypted)
                        Text(
                            text = if (hasAcoustIdKey) {
                                stringResource(R.string.settings_acoustid_saved, acoustIdKeyHint ?: encryptedFallback)
                            } else {
                                stringResource(R.string.settings_acoustid_optional)
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = acoustIdDraft,
                            onValueChange = { acoustIdDraft = it },
                            label = {
                                Text(
                                    if (hasAcoustIdKey) stringResource(R.string.settings_acoustid_replace_hint)
                                    else stringResource(R.string.settings_acoustid_enter_hint)
                                )
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onSaveAcoustIdKey(acoustIdDraft)
                                acoustIdDraft = ""
                            },
                            enabled = acoustIdDraft.isNotBlank()
                        ) { Text(stringResource(R.string.action_save)) }
                        if (hasAcoustIdKey) {
                            TextButton(onClick = onClearAcoustIdKey) { Text(stringResource(R.string.action_clear)) }
                        }
                    }
                }
            }
        }

        // Multi-Provider AI Manager Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_ai_manager_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = stringResource(R.string.settings_ai_manager_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                val defaultCustomName = stringResource(R.string.ai_preset_custom)
                Button(
                    onClick = {
                        editingProvider = AiProviderConfig(
                            id = UUID.randomUUID().toString().take(8),
                            name = defaultCustomName,
                            providerType = AiProviderType.OPENAI_COMPATIBLE,
                            baseUrl = AiProviderType.OPENAI_COMPATIBLE.defaultBaseUrl,
                            modelName = AiProviderType.OPENAI_COMPATIBLE.defaultModel,
                            enabled = true
                        )
                    },
                    modifier = Modifier.testTag("add_ai_provider_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.action_add))
                }
            }
        }

        items(settings.aiProviders, key = { it.id }) { provider ->
            val isActive = settings.activeAiProviderId == provider.id
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            RadioButton(
                                selected = isActive,
                                onClick = { onSelectActiveAiProvider(provider.id) }
                            )
                            Column {
                                Text(provider.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = stringResource(
                                        R.string.settings_provider_meta,
                                        stringResource(provider.providerType.labelRes),
                                        provider.modelName
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { editingProvider = provider }) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.settings_configure_provider_desc)
                            )
                        }
                        if (settings.aiProviders.size > 1) {
                            IconButton(onClick = { onDeleteAiProvider(provider.id) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = stringResource(R.string.settings_delete_provider_desc)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = provider.baseUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = if (provider.hasStoredKey) HealthGood.copy(alpha = 0.15f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = if (provider.hasStoredKey) Icons.Filled.CheckCircle else Icons.Filled.Key,
                                    contentDescription = null,
                                    tint = if (provider.hasStoredKey) HealthGood else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                                Text(
                                    text = when {
                                        provider.hasStoredKey -> provider.maskedKeyHint ?: stringResource(R.string.settings_provider_encrypted)
                                        !provider.providerType.requiresApiKey -> stringResource(R.string.settings_provider_local_no_key)
                                        else -> stringResource(R.string.settings_provider_no_key)
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        if (provider.hasStoredKey) {
                            TextButton(onClick = { onClearProviderKey(provider.id) }) {
                                Text(stringResource(R.string.settings_revoke_key))
                            }
                        }
                    }
                }
            }
        }

        // About & Footer
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(R.string.settings_about_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.app_footer),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(84.dp))
        }
    }

    editingProvider?.let { initial ->
        ProviderEditDialog(
            initial = initial,
            onDismiss = { editingProvider = null },
            onSave = { updatedConfig, rawKey ->
                onSaveAiProvider(updatedConfig, rawKey)
                editingProvider = null
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProviderEditDialog(
    initial: AiProviderConfig,
    onDismiss: () -> Unit,
    onSave: (AiProviderConfig, String?) -> Unit
) {
    var providerType by remember { mutableStateOf(initial.providerType) }
    var name by remember { mutableStateOf(initial.name) }
    var baseUrl by remember { mutableStateOf(initial.baseUrl) }
    var modelName by remember { mutableStateOf(initial.modelName) }
    var enabled by remember { mutableStateOf(initial.enabled) }
    var newApiKey by remember { mutableStateOf("") }
    var dropdownExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_dialog_ai_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = stringResource(providerType.labelRes),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.settings_dialog_preset)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        AiProviderType.entries.forEach { preset ->
                            val presetLabel = stringResource(preset.labelRes)
                            DropdownMenuItem(
                                text = { Text(presetLabel) },
                                onClick = {
                                    providerType = preset
                                    baseUrl = preset.defaultBaseUrl
                                    modelName = preset.defaultModel
                                    if (name.isBlank()) {
                                        name = presetLabel
                                    }
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.settings_dialog_display_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text(stringResource(R.string.settings_dialog_base_url)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text(stringResource(R.string.settings_dialog_model_id)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newApiKey,
                    onValueChange = { newApiKey = it },
                    label = {
                        Text(
                            if (initial.hasStoredKey) stringResource(R.string.settings_dialog_key_replace)
                            else stringResource(R.string.settings_dialog_key_new)
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_provider_key_input")
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_dialog_enabled))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name,
                            providerType = providerType,
                            baseUrl = baseUrl,
                            modelName = modelName,
                            enabled = enabled
                        ),
                        newApiKey.takeIf { it.isNotBlank() }
                    )
                },
                modifier = Modifier.testTag("save_ai_provider_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
