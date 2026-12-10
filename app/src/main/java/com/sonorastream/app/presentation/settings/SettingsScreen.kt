package com.sonorastream.app.presentation.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.AppIconVariant
import com.sonorastream.app.domain.model.EbuR128Mode
import com.sonorastream.app.domain.model.LinerPolarityPreference
import com.sonorastream.app.domain.model.ThemePolarity
import com.sonorastream.app.presentation.components.Cut33FilterChip
import com.sonorastream.app.presentation.components.Cut33IconButton
import com.sonorastream.app.presentation.components.LegalAttributionBanner
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.i18n.Cut33LocaleHelper
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.theme.Cut33Theme
import kotlinx.coroutines.launch

/**
 * Pantalla de Ajustes (Control de Estudio — CUT 33 v7.0 §8.8):
 * - Lista limpia sobre bg.canvas organizada en 5 capítulos exactos.
 * - Mantiene 100% sincronizados EBU R128, Modo Directo USB y Seekprint con Ruta de Señal.
 * - Resiliente a escalado de fuente hasta 200% mediante FlowRow y bloques con alto adaptativo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenSignalPath: () -> Unit,
    onShowMessage: (Int) -> Unit,
    contentBottomPadding: Dp,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.preferences
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedLanguageTag by remember { mutableStateOf(Cut33LocaleHelper.currentAppLocaleTag()) }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageStats()
    }

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportShelf(uri) { success ->
                onShowMessage(
                    if (success) R.string.settings_export_success else R.string.settings_export_error
                )
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setArtistReleaseNotificationsEnabled(true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgCanvas)
            .statusBarsPadding()
            .testTag("settings_screen")
    ) {
        // Cabecera limpia con botón Volver y título de estudio
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Cut33IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("settings_back_button")
            ) {
                Icon(
                    painter = painterResource(id = Cut33Icons.Back),
                    contentDescription = stringResource(id = R.string.detail_back),
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.settings_title),
                    style = Cut33Theme.typography.sectionTitle,
                    color = colors.inkPrimary
                )
            }

            Cut33IconButton(
                onClick = onOpenSignalPath,
                modifier = Modifier.testTag("settings_signal_path_button")
            ) {
                Icon(
                    painter = painterResource(id = Cut33Icons.SignalPath),
                    contentDescription = stringResource(id = R.string.label_signal_path),
                    tint = colors.accentBrass,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = spacing.screenHorizontal,
                    end = spacing.screenHorizontal,
                    top = 14.dp,
                    bottom = contentBottomPadding + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                // =============================================================
                // 1. APARIENCIA Y LECTURA
                // =============================================================
                item(key = "ch_appearance") {
                    SettingsChapterHeader(title = stringResource(id = R.string.settings_ch_appearance))
                }

                item(key = "app_language") {
                    SettingsChipGroupBlock(
                        label = stringResource(id = R.string.settings_language_label)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Cut33LocaleHelper.supportedLocaleOptions.forEach { option ->
                                val chipLabel = option.nativeName
                                    ?: stringResource(id = R.string.settings_language_system)
                                val tagKey = option.languageTag ?: "system"
                                Cut33FilterChip(
                                    label = chipLabel,
                                    selected = selectedLanguageTag == option.languageTag,
                                    onClick = {
                                        selectedLanguageTag = option.languageTag
                                        scope.launch {
                                            Cut33LocaleHelper.applyAppLocaleAndNotify(
                                                context = context,
                                                languageTag = option.languageTag
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("settings_language_$tagKey")
                                )
                            }
                        }
                        Text(
                            text = stringResource(id = R.string.settings_language_summary),
                            style = Cut33Theme.typography.bodyUI,
                            color = colors.inkMuted
                        )
                    }
                }

                item(key = "theme_polarity") {
                    SettingsChipGroupBlock(
                        label = stringResource(id = R.string.settings_theme_label)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Cut33FilterChip(
                                label = stringResource(id = R.string.settings_theme_room),
                                selected = prefs.themePolarity == ThemePolarity.ROOM,
                                onClick = { viewModel.setThemePolarity(ThemePolarity.ROOM) },
                                modifier = Modifier.testTag("settings_theme_room")
                            )
                            Cut33FilterChip(
                                label = stringResource(id = R.string.settings_theme_paper),
                                selected = prefs.themePolarity == ThemePolarity.PAPER,
                                onClick = { viewModel.setThemePolarity(ThemePolarity.PAPER) },
                                modifier = Modifier.testTag("settings_theme_paper")
                            )
                            Cut33FilterChip(
                                label = stringResource(id = R.string.settings_theme_system),
                                selected = prefs.themePolarity == ThemePolarity.SYSTEM,
                                onClick = { viewModel.setThemePolarity(ThemePolarity.SYSTEM) },
                                modifier = Modifier.testTag("settings_theme_system")
                            )
                        }
                    }
                }

                item(key = "liner_polarity") {
                    SettingsChipGroupBlock(
                        label = stringResource(id = R.string.settings_liner_polarity_label)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Cut33FilterChip(
                                label = stringResource(id = R.string.settings_liner_inherit),
                                selected = prefs.linerPolarityPreference == LinerPolarityPreference.INHERIT,
                                onClick = { viewModel.setLinerPolarityPreference(LinerPolarityPreference.INHERIT) },
                                modifier = Modifier.testTag("settings_liner_inherit")
                            )
                            Cut33FilterChip(
                                label = stringResource(id = R.string.settings_liner_paper),
                                selected = prefs.linerPolarityPreference == LinerPolarityPreference.PAPER,
                                onClick = { viewModel.setLinerPolarityPreference(LinerPolarityPreference.PAPER) },
                                modifier = Modifier.testTag("settings_liner_paper")
                            )
                            Cut33FilterChip(
                                label = stringResource(id = R.string.settings_liner_night),
                                selected = prefs.linerPolarityPreference == LinerPolarityPreference.NIGHT,
                                onClick = { viewModel.setLinerPolarityPreference(LinerPolarityPreference.NIGHT) },
                                modifier = Modifier.testTag("settings_liner_night")
                            )
                        }
                    }
                }

                item(key = "app_icon_variant") {
                    SettingsChipGroupBlock(
                        label = stringResource(id = R.string.settings_icon_label)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Cut33FilterChip(
                                label = stringResource(id = R.string.settings_icon_room),
                                selected = prefs.appIconVariant == AppIconVariant.ROOM,
                                onClick = { viewModel.setAppIconVariant(AppIconVariant.ROOM) },
                                modifier = Modifier.testTag("settings_icon_room")
                            )
                            Cut33FilterChip(
                                label = stringResource(id = R.string.settings_icon_paper),
                                selected = prefs.appIconVariant == AppIconVariant.PAPER,
                                onClick = { viewModel.setAppIconVariant(AppIconVariant.PAPER) },
                                modifier = Modifier.testTag("settings_icon_paper")
                            )
                        }
                    }
                }

                item(key = "ambient_bleed_toggle") {
                    SettingsSwitchRow(
                        title = stringResource(id = R.string.settings_ambient_bleed),
                        checked = prefs.ambientBleedEnabled,
                        onCheckedChange = viewModel::setAmbientBleedEnabled,
                        testTag = "settings_ambient_bleed_switch"
                    )
                }

                item(key = "micro_grain_toggle") {
                    SettingsSwitchRow(
                        title = stringResource(id = R.string.settings_micro_grain),
                        checked = prefs.microGrainEnabled,
                        onCheckedChange = viewModel::setMicroGrainEnabled,
                        testTag = "settings_micro_grain_switch"
                    )
                }

                // =============================================================
                // 2. AUDIO Y REPRODUCCIÓN
                // =============================================================
                item(key = "ch_audio") {
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingsChapterHeader(title = stringResource(id = R.string.settings_ch_audio))
                }

                item(key = "gapless_status") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(Cut33Theme.shapes.control)
                            .background(colors.bgSurface1)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(id = R.string.settings_gapless_label),
                            style = Cut33Theme.typography.trackTitle,
                            color = colors.inkPrimary,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                        )
                        Text(
                            text = stringResource(id = R.string.settings_gapless_active),
                            style = Cut33Theme.typography.archiveMono,
                            color = colors.semanticHuman
                        )
                    }
                }

                item(key = "ebu_r128_mode") {
                    SettingsChipGroupBlock(
                        label = stringResource(id = R.string.settings_ebu_label)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Cut33FilterChip(
                                label = stringResource(id = R.string.signal_ebu_album),
                                selected = prefs.ebuR128Mode == EbuR128Mode.ALBUM,
                                onClick = { viewModel.setEbuR128Mode(EbuR128Mode.ALBUM) },
                                modifier = Modifier.testTag("settings_ebu_album")
                            )
                            Cut33FilterChip(
                                label = stringResource(id = R.string.signal_ebu_cut),
                                selected = prefs.ebuR128Mode == EbuR128Mode.CUT,
                                onClick = { viewModel.setEbuR128Mode(EbuR128Mode.CUT) },
                                modifier = Modifier.testTag("settings_ebu_cut")
                            )
                            Cut33FilterChip(
                                label = stringResource(id = R.string.signal_ebu_off),
                                selected = prefs.ebuR128Mode == EbuR128Mode.OFF,
                                onClick = { viewModel.setEbuR128Mode(EbuR128Mode.OFF) },
                                modifier = Modifier.testTag("settings_ebu_off")
                            )
                        }
                    }
                }

                item(key = "usb_direct_toggle") {
                    val usbDescRes = when {
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                            R.string.signal_usb_api_old
                        }
                        uiState.signalPath.usbBitPerfectSupported -> R.string.signal_usb_supported
                        uiState.signalPath.usbDeviceConnected -> R.string.signal_usb_negotiated_desc
                        else -> R.string.signal_usb_unsupported
                    }
                    SettingsSwitchRow(
                        title = stringResource(id = R.string.signal_usb_toggle_title),
                        subtitle = stringResource(id = usbDescRes),
                        checked = prefs.usbDirectModeOptIn,
                        onCheckedChange = viewModel::setUsbDirectModeOptIn,
                        enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                        testTag = "settings_usb_direct_switch"
                    )
                }

                item(key = "seekprint_toggle") {
                    SettingsSwitchRow(
                        title = stringResource(id = R.string.signal_seekprint_toggle),
                        checked = prefs.seekprintEnabled,
                        onCheckedChange = viewModel::setSeekprintEnabled,
                        testTag = "settings_seekprint_switch"
                    )
                }

                item(key = "sonic_logo_toggle") {
                    SettingsSwitchRow(
                        title = stringResource(id = R.string.settings_sonic_logo),
                        subtitle = stringResource(id = R.string.settings_sonic_logo_desc),
                        checked = prefs.sonicLogoEnabled,
                        onCheckedChange = viewModel::setSonicLogoEnabled,
                        testTag = "settings_sonic_logo_switch"
                    )
                }

                // =============================================================
                // 3. PRIVACIDAD Y DIARIO
                // =============================================================
                item(key = "ch_privacy") {
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingsChapterHeader(title = stringResource(id = R.string.settings_ch_privacy))
                }

                item(key = "ghost_mode_toggle") {
                    SettingsSwitchRow(
                        title = stringResource(id = R.string.settings_ghost_mode),
                        subtitle = stringResource(id = R.string.settings_ghost_mode_desc),
                        checked = prefs.ghostModeEnabled,
                        onCheckedChange = viewModel::setGhostModeEnabled,
                        testTag = "settings_ghost_mode_switch"
                    )
                }

                item(key = "diary_autolog_toggle") {
                    SettingsSwitchRow(
                        title = stringResource(id = R.string.settings_diary_autolog),
                        subtitle = stringResource(id = R.string.settings_diary_autolog_desc),
                        checked = prefs.diaryAutoLogEnabled,
                        onCheckedChange = viewModel::setDiaryAutoLogEnabled,
                        testTag = "settings_diary_autolog_switch"
                    )
                }

                item(key = "weekly_recap_toggle") {
                    SettingsSwitchRow(
                        title = stringResource(id = R.string.settings_weekly_recap),
                        checked = prefs.weeklyRecapEnabled,
                        onCheckedChange = viewModel::setWeeklyRecapEnabled,
                        testTag = "settings_weekly_recap_switch"
                    )
                }

                // =============================================================
                // 4. COLECCIÓN Y OFFLINE
                // =============================================================
                item(key = "ch_collection") {
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingsChapterHeader(title = stringResource(id = R.string.settings_ch_collection))
                }

                item(key = "storage_telemetry") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(Cut33Theme.shapes.control)
                            .background(colors.bgSurface1)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(id = R.string.settings_offline_usage),
                                style = Cut33Theme.typography.bodyUI,
                                color = colors.inkSecondary,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = "${uiState.offlineDownloadCount} · ${
                                    Formatter.formatShortFileSize(context, uiState.offlineBytes)
                                }",
                                style = Cut33Theme.typography.archiveMono,
                                color = colors.inkPrimary
                            )
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(id = R.string.settings_cache_usage),
                                style = Cut33Theme.typography.bodyUI,
                                color = colors.inkSecondary,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = Formatter.formatShortFileSize(context, uiState.tempCacheBytes),
                                style = Cut33Theme.typography.archiveMono,
                                color = colors.inkPrimary
                            )
                        }
                    }
                }

                item(key = "clear_cache_action") {
                    SettingsActionRow(
                        iconRes = Cut33Icons.Trash,
                        title = stringResource(id = R.string.settings_clear_cache),
                        subtitle = stringResource(id = R.string.settings_clear_cache_desc),
                        isLoading = uiState.isClearingCache,
                        onClick = {
                            viewModel.clearTemporaryCache {
                                onShowMessage(R.string.settings_cache_cleared)
                            }
                        },
                        testTag = "settings_clear_cache_row"
                    )
                }

                item(key = "export_shelf_action") {
                    SettingsActionRow(
                        iconRes = Cut33Icons.Export,
                        title = stringResource(id = R.string.settings_export_shelf),
                        subtitle = stringResource(id = R.string.settings_export_shelf_desc),
                        isLoading = uiState.isExporting,
                        onClick = { exportDocumentLauncher.launch("cut33-shelf-backup.json") },
                        testTag = "settings_export_shelf_row"
                    )
                }

                // =============================================================
                // 5. NOTIFICACIONES
                // =============================================================
                item(key = "ch_notifications") {
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingsChapterHeader(title = stringResource(id = R.string.settings_ch_notifications))
                }

                item(key = "artist_release_notifications") {
                    SettingsSwitchRow(
                        title = stringResource(id = R.string.settings_artist_notifications),
                        subtitle = stringResource(id = R.string.settings_artist_notifications_desc),
                        checked = prefs.artistReleaseNotificationsEnabled,
                        onCheckedChange = { wantEnabled ->
                            if (!wantEnabled) {
                                viewModel.setArtistReleaseNotificationsEnabled(false)
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    viewModel.setArtistReleaseNotificationsEnabled(true)
                                } else {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                }
                            } else {
                                viewModel.setArtistReleaseNotificationsEnabled(true)
                            }
                        },
                        testTag = "settings_artist_notifications_switch"
                    )
                }

                // =============================================================
                // 6. ACERCA DE Y FUENTES
                // =============================================================
                item(key = "ch_about") {
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingsChapterHeader(title = stringResource(id = R.string.settings_ch_about))
                }

                item(key = "settings_legal_footer") {
                    LegalAttributionBanner()
                }
            }
        }
    }
}

@Composable
private fun SettingsChapterHeader(title: String) {
    val colors = Cut33Theme.colors
    val activeLocale = LocalContext.current.cut33ActiveLocale()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title.uppercase(activeLocale),
            style = Cut33Theme.typography.labelUI,
            color = colors.accentVermilionTx
        )
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
    }
}

@Composable
private fun SettingsChipGroupBlock(
    label: String,
    content: @Composable () -> Unit
) {
    val colors = Cut33Theme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = Cut33Theme.typography.trackTitle,
            color = colors.inkPrimary
        )
        content()
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    subtitle: String? = null,
    enabled: Boolean = true
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = spacing.minTouchTarget)
                .clickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Switch,
                    onClick = { onCheckedChange(!checked) }
                )
                .padding(vertical = 8.dp)
                .testTag(testTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = Cut33Theme.typography.trackTitle,
                    color = if (enabled) colors.inkPrimary else colors.inkMuted
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = Cut33Theme.typography.bodyUI,
                        color = colors.inkSecondary
                    )
                }
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.bgCanvas,
                    checkedTrackColor = colors.inkPrimary,
                    uncheckedThumbColor = colors.inkSecondary,
                    uncheckedTrackColor = colors.bgSurface2,
                    uncheckedBorderColor = colors.borderStrong
                )
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
    }
}

@Composable
private fun SettingsActionRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    isLoading: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(Cut33Theme.shapes.control)
            .background(colors.bgSurface1)
            .clickable(
                enabled = !isLoading,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = spacing.minTouchTarget)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = colors.accentVermilion,
                modifier = Modifier.size(19.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = Cut33Theme.typography.trackTitle,
                    color = colors.inkPrimary
                )
                Text(
                    text = subtitle,
                    style = Cut33Theme.typography.bodyUI,
                    color = colors.inkSecondary
                )
            }
        }

        if (isLoading) {
            val pulseTransition = rememberInfiniteTransition(label = "settings_action_pulse")
            val pulseAlpha by pulseTransition.animateFloat(
                initialValue = 0.25f,
                targetValue = 0.85f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 700),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "settings_action_alpha"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(colors.accentVermilion.copy(alpha = pulseAlpha))
            )
        }
    }
}
