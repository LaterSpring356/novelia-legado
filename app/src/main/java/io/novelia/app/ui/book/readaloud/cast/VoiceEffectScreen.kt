// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.readaloud.cast

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.data.entities.VoiceEffectPreset
import io.novelia.app.help.readaloud.effect.VoiceEffectAudio
import io.novelia.app.help.readaloud.effect.VoiceEffectStore
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.adaptiveContentPaddingOnlyVertical
import io.novelia.app.ui.theme.adaptiveHorizontalPadding
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.series.MediumPlainButton
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.player.PlayerAdjustmentSlider
import io.novelia.app.ui.widget.components.settingItem.TinyClickableSettingItem
import io.novelia.app.ui.widget.components.settingItem.TinySwitchSettingItem
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel
import java.util.Locale

@Composable
fun VoiceEffectRouteScreen(
    onBackClick: () -> Unit,
    viewModel: VoiceEffectViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull().orEmpty()
            viewModel.onIntent(VoiceEffectIntent.ImportFrom(text))
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            viewModel.onIntent(VoiceEffectIntent.ExportTo(uri))
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is VoiceEffectEffect.ShowToast -> context.toastOnUi(effect.message)
                VoiceEffectEffect.OpenImporter -> importLauncher.launch(arrayOf("application/json", "text/*"))
                is VoiceEffectEffect.SaveExporter -> exportLauncher.launch(effect.fileName)
            }
        }
    }

    VoiceEffectScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onBackClick = onBackClick,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceEffectScreen(
    state: VoiceEffectUiState,
    onIntent: (VoiceEffectIntent) -> Unit,
    onBackClick: () -> Unit,
) {
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.voice_effect_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = { TopBarNavigationButton(onClick = onBackClick) },
                actions = {
                    TopBarActionButton(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.voice_effect_create),
                        onClick = { onIntent(VoiceEffectIntent.ShowCreate) },
                    )
                    TopBarActionButton(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.voice_effect_import_export),
                        onClick = { onIntent(VoiceEffectIntent.ShowIoSheet) },
                    )
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = adaptiveContentPaddingOnlyVertical(
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "__off__") {
                val isOff = state.activePresetName.isBlank()
                NormalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveHorizontalPadding(),
                    onClick = { onIntent(VoiceEffectIntent.SelectActive(VoiceEffectStore.NONE)) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        AppText(
                            text = stringResource(R.string.voice_effect_off),
                            style = LegadoTheme.typography.titleSmall,
                            fontWeight = if (isOff) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        if (isOff) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.voice_effect_active_tag),
                                tint = LegadoTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            items(state.rows, key = { it.preset.name }) { row ->
                val active = state.activePresetName == row.preset.name && row.preset.enabled
                NormalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveHorizontalPadding(),
                    onClick = {
                        if (row.preset.enabled) {
                            onIntent(VoiceEffectIntent.SelectActive(row.preset.name))
                        }
                    },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                AppText(
                                    text = row.preset.name,
                                    style = LegadoTheme.typography.titleSmall,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                )
                                if (active) {
                                    AppText(
                                        text = stringResource(R.string.voice_effect_active_tag),
                                        style = LegadoTheme.typography.labelSmall,
                                        color = LegadoTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onIntent(VoiceEffectIntent.ShowEdit(row.preset)) }) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = stringResource(R.string.voice_effect_edit),
                                    )
                                }
                                IconButton(onClick = { onIntent(VoiceEffectIntent.ShowDelete(row.preset)) }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.voice_effect_delete_title),
                                    )
                                }
                                Switch(
                                    checked = row.preset.enabled,
                                    onCheckedChange = {
                                        onIntent(VoiceEffectIntent.Toggle(row.preset.name, it))
                                    },
                                )
                            }
                        }
                        AppText(
                            text = row.summary,
                            style = LegadoTheme.typography.bodySmall,
                            color = if (row.sessionLayerDropped) {
                                LegadoTheme.colorScheme.error
                            } else {
                                LegadoTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }

    state.editTarget?.let { target ->
        VoiceEffectEditDialog(
            preset = target,
            isNew = state.isNew,
            onDismiss = { onIntent(VoiceEffectIntent.DismissEdit) },
            onSave = { onIntent(VoiceEffectIntent.Save(it)) },
        )
    }

    state.deleteTarget?.let { target ->
        AppAlertDialog(
            show = true,
            onDismissRequest = { onIntent(VoiceEffectIntent.DismissDelete) },
            title = stringResource(R.string.voice_effect_delete_title),
            text = stringResource(R.string.voice_effect_delete_confirm, target.name),
            onConfirm = { onIntent(VoiceEffectIntent.Delete(target.name)) },
            onDismiss = { onIntent(VoiceEffectIntent.DismissDelete) },
        )
    }

    if (state.showIoSheet) {
        AppModalBottomSheet(
            show = true,
            title = stringResource(R.string.voice_effect_import_export),
            onDismissRequest = { onIntent(VoiceEffectIntent.DismissIoSheet) },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                TinyClickableSettingItem(
                    title = stringResource(R.string.voice_effect_restore_builtins),
                    onClick = {
                        onIntent(VoiceEffectIntent.DismissIoSheet)
                        onIntent(VoiceEffectIntent.RestoreBuiltins)
                    },
                )
                TinyClickableSettingItem(
                    title = stringResource(R.string.voice_effect_import),
                    onClick = { onIntent(VoiceEffectIntent.OpenImporter) },
                )
                TinyClickableSettingItem(
                    title = stringResource(R.string.voice_effect_export),
                    onClick = { onIntent(VoiceEffectIntent.RequestExporter) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceEffectEditDialog(
    preset: VoiceEffectPreset,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (VoiceEffectPreset) -> Unit,
) {
    var name by remember(preset) { mutableStateOf(preset.name) }
    var pitch by remember(preset) { mutableFloatStateOf(preset.pitch.coerceIn(VoiceEffectAudio.MIN_PITCH, VoiceEffectAudio.MAX_PITCH)) }
    var speed by remember(preset) { mutableFloatStateOf(preset.speed.coerceIn(VoiceEffectAudio.MIN_SPEED, VoiceEffectAudio.MAX_SPEED)) }
    var reverbPreset by remember(preset) { mutableIntStateOf(preset.reverbPreset) }
    var metal by remember(preset) { mutableStateOf(preset.metal) }

    val reverbOptions = listOf(
        VoiceEffectStore.REVERB_NONE to R.string.voice_effect_reverb_none,
        VoiceEffectStore.REVERB_SMALL_ROOM to R.string.voice_effect_reverb_small_room,
        VoiceEffectStore.REVERB_MEDIUM_ROOM to R.string.voice_effect_reverb_medium_room,
        VoiceEffectStore.REVERB_LARGE_ROOM to R.string.voice_effect_reverb_large_room,
        VoiceEffectStore.REVERB_MEDIUM_HALL to R.string.voice_effect_reverb_medium_hall,
        VoiceEffectStore.REVERB_LARGE_HALL to R.string.voice_effect_reverb_large_hall,
        VoiceEffectStore.REVERB_PLATE to R.string.voice_effect_reverb_plate,
    )

    AppAlertDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = stringResource(if (isNew) R.string.voice_effect_create else R.string.voice_effect_edit),
        confirmEnabled = name.trim().isNotEmpty(),
        onConfirm = {
            onSave(
                preset.copy(
                    name = name.trim(),
                    pitch = pitch,
                    speed = speed,
                    reverbPreset = reverbPreset,
                    metal = metal,
                ),
            )
        },
        onDismiss = onDismiss,
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppTextField(
                    value = name,
                    onValueChange = { if (isNew) name = it },
                    label = stringResource(R.string.voice_effect_name),
                    enabled = isNew,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                PlayerAdjustmentSlider(
                    title = stringResource(R.string.voice_effect_pitch),
                    value = pitch,
                    valueLabel = String.format(Locale.getDefault(), "%.2f×", pitch),
                    startLabel = "0.40×",
                    endLabel = "2.50×",
                    valueRange = VoiceEffectAudio.MIN_PITCH..VoiceEffectAudio.MAX_PITCH,
                    steps = 0,
                    onValueChange = { pitch = it },
                    onValueChangeFinished = {},
                )
                PlayerAdjustmentSlider(
                    title = stringResource(R.string.voice_effect_speed),
                    value = speed,
                    valueLabel = String.format(Locale.getDefault(), "%.2f×", speed),
                    startLabel = "0.50×",
                    endLabel = "2.00×",
                    valueRange = VoiceEffectAudio.MIN_SPEED..VoiceEffectAudio.MAX_SPEED,
                    steps = 0,
                    onValueChange = { speed = it },
                    onValueChangeFinished = {},
                )
                AppText(
                    text = stringResource(R.string.voice_effect_reverb),
                    style = LegadoTheme.typography.labelLarge,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    reverbOptions.forEach { (value, labelRes) ->
                        MediumPlainButton(
                            text = stringResource(labelRes),
                            selected = reverbPreset == value,
                            onClick = { reverbPreset = value },
                        )
                    }
                }
                TinySwitchSettingItem(
                    title = stringResource(R.string.voice_effect_metal),
                    checked = metal,
                    onCheckedChange = { metal = it },
                )
                Spacer(Modifier.height(4.dp))
            }
        },
    )
}
