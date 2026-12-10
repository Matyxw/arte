package com.sonorastream.app.presentation.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.LinerPolarityPreference
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.media.PlaybackProgress
import com.sonorastream.app.media.SignalOutputRoute
import com.sonorastream.app.presentation.atmosphere.AmbientBleedAtmosphere
import com.sonorastream.app.presentation.atmosphere.AmbientBleedEngine
import com.sonorastream.app.presentation.components.CastRouteButton
import com.sonorastream.app.presentation.components.Cut33Artwork
import com.sonorastream.app.presentation.components.Cut33IconButton
import com.sonorastream.app.presentation.components.Cut33SharedKeys
import com.sonorastream.app.presentation.components.ElSurcoScrubber
import com.sonorastream.app.presentation.components.LiveBadge
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.components.cut33SharedElement
import com.sonorastream.app.presentation.components.cut33SharedTitleBounds
import com.sonorastream.app.presentation.components.formatDurationMs
import com.sonorastream.app.presentation.haptics.Cut33HapticEvent
import com.sonorastream.app.presentation.haptics.rememberCut33Haptics
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.theme.Cut33Motion
import com.sonorastream.app.presentation.theme.Cut33Theme
import com.sonorastream.app.presentation.theme.rememberReducedMotion
import com.sonorastream.app.presentation.theme.shiftOklabLightness
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

private enum class StageMode {
    STAND,
    LINER_NOTES,
    UP_NEXT
}

/**
 * El Escenario — Reproductor a pantalla completa de CUT 33 (v7.0 §8.3, §3.4 & §9.4):
 * - Integrado dentro del SharedTransitionLayout raíz (cero ModalBottomSheet separado) con PredictiveBackHandler.
 * - Atmósfera viva de 3 capas (AmbientBleedAtmosphere con micro-grano OLED 2.5%).
 * - Cabecera con badge interactivo de Ruta de Señal + ••• Hoja de Acciones.
 * - Tres modos inferiores: Atril · Libreto & Notas (hereda polaridad + override Papel) · A Continuación.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun FullPlayerSheet(
    uiState: PlayerUiState,
    playbackProgressFlow: StateFlow<PlaybackProgress>,
    appDarkTheme: Boolean,
    ambientBleedEngine: AmbientBleedEngine,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSkipToNext: () -> Unit,
    onSkipToPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    onToggleFavorite: (PlayableItem) -> Unit,
    onOpenSignalPath: () -> Unit,
    onOpenMoreActions: (PlayableItem) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onClearError: () -> Unit = {},
    widthSizeClass: WindowWidthSizeClass = WindowWidthSizeClass.Compact,
    hingeWidthDp: Dp = 0.dp,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val item = uiState.currentItem ?: return
    val playback = uiState.playback
    val prefs = uiState.audioPreferences
    val reducedMotion = rememberReducedMotion()
    val haptics = rememberCut33Haptics()
    val isWideStage = widthSizeClass != WindowWidthSizeClass.Compact

    var activeMode by rememberSaveable { mutableStateOf(StageMode.STAND) }
    var wideRightMode by rememberSaveable { mutableStateOf(StageMode.LINER_NOTES) }
    // null = sigue preferencia de Ajustes; true = forzar Papel; false = forzar Nocturno
    var linerPaperOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }

    val configuredLinerDark = when (prefs.linerPolarityPreference) {
        LinerPolarityPreference.INHERIT -> appDarkTheme
        LinerPolarityPreference.PAPER -> false
        LinerPolarityPreference.NIGHT -> true
    }

    val isLinerVisible = if (isWideStage) wideRightMode == StageMode.LINER_NOTES else activeMode == StageMode.LINER_NOTES
    val linerEffectiveDarkTheme = when (linerPaperOverride) {
        true -> false
        false -> true
        null -> configuredLinerDark
    }

    val effectiveDarkTheme = if (!isWideStage && activeMode == StageMode.LINER_NOTES) {
        linerEffectiveDarkTheme
    } else {
        appDarkTheme
    }

    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler(enabled = true) { progress ->
        try {
            progress.collect { backEvent ->
                predictiveBackProgress = backEvent.progress.coerceIn(0f, 1f)
            }
            predictiveBackProgress = 0f
            onDismiss()
        } catch (_: CancellationException) {
            predictiveBackProgress = 0f
        }
    }

    val view = LocalView.current
    DisposableEffect(appDarkTheme) {
        onDispose {
            val activity = view.context.findActivity()
            activity?.window?.let { window ->
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !appDarkTheme
                controller.isAppearanceLightNavigationBars = !appDarkTheme
            }
        }
    }

    Cut33Theme(darkTheme = effectiveDarkTheme) {
        val colors = Cut33Theme.colors
        val spacing = Cut33Theme.spacing

        AmbientBleedAtmosphere(
            itemId = item.id,
            artworkUrl = item.artworkUrl,
            ambientBleedEngine = ambientBleedEngine,
            ambientBleedEnabled = prefs.ambientBleedEnabled,
            showMicroGrain = prefs.microGrainEnabled,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = 1f - 0.08f * predictiveBackProgress
                    scaleX = scale
                    scaleY = scale
                    translationY = predictiveBackProgress * 44.dp.toPx()
                }
                .testTag("full_player_stage")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .widthIn(max = if (isWideStage) 1080.dp else 580.dp)
                    .align(Alignment.TopCenter)
                    .padding(horizontal = spacing.screenHorizontal, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Cabecera: Colapsar · Origen + Ruta de Señal · Polaridad Papel / Más acciones
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Cut33IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("full_player_collapse_button")
                    ) {
                        Icon(
                            painter = painterResource(id = Cut33Icons.Collapse),
                            contentDescription = stringResource(id = R.string.player_collapse),
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(
                                id = if (item.isLive) R.string.player_live_247 else R.string.player_full_session
                            ),
                            style = Cut33Theme.typography.labelUI,
                            color = colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        val signalColor = if (playback.signalPath.outputRoute == SignalOutputRoute.USB_BIT_PERFECT) {
                            colors.semanticHuman
                        } else {
                            colors.accentBrass
                        }
                        Row(
                            modifier = Modifier
                                .clip(Cut33Theme.shapes.control)
                                .background(colors.bgSurface1.copy(alpha = 0.85f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                    onClick = onOpenSignalPath
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("full_player_signal_badge"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = Cut33Icons.SignalPath),
                                contentDescription = stringResource(id = R.string.label_signal_path),
                                tint = signalColor,
                                modifier = Modifier.size(13.dp)
                            )
                            val context = LocalContext.current
                            Text(
                                text = playback.signalPath.compactBadgeLabel(context),
                                style = Cut33Theme.typography.archiveMono,
                                color = signalColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isLinerVisible) {
                            Cut33IconButton(
                                onClick = {
                                    linerPaperOverride = if (linerEffectiveDarkTheme) true else false
                                },
                                modifier = Modifier.testTag("stage_liner_polarity_toggle")
                            ) {
                                Icon(
                                    painter = painterResource(id = Cut33Icons.ThemePolarity),
                                    contentDescription = stringResource(
                                        id = if (linerEffectiveDarkTheme) {
                                            R.string.stage_paper_toggle
                                        } else {
                                            R.string.stage_night_toggle
                                        }
                                    ),
                                    tint = colors.inkPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        CastRouteButton(tintColor = colors.inkPrimary)

                        Cut33IconButton(
                            onClick = { onOpenMoreActions(item) },
                            modifier = Modifier.testTag("full_player_more_button")
                        ) {
                            Icon(
                                painter = painterResource(id = Cut33Icons.More),
                                contentDescription = stringResource(id = R.string.stage_more_desc),
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (isWideStage) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            StageStandContent(
                                uiState = uiState,
                                playbackProgressFlow = playbackProgressFlow,
                                item = item,
                                reducedMotion = reducedMotion,
                                onTogglePlayPause = {
                                    haptics.perform(Cut33HapticEvent.PLAY_PAUSE)
                                    onTogglePlayPause()
                                },
                                onSeekTo = onSeekTo,
                                onSeekBy = onSeekBy,
                                onSkipToNext = {
                                    haptics.perform(Cut33HapticEvent.SIDE_FLIP_THUD)
                                    onSkipToNext()
                                },
                                onSkipToPrevious = {
                                    haptics.perform(Cut33HapticEvent.SIDE_FLIP_THUD)
                                    onSkipToPrevious()
                                },
                                onToggleShuffle = onToggleShuffle,
                                onCycleRepeatMode = onCycleRepeatMode,
                                onToggleFavorite = {
                                    haptics.perform(Cut33HapticEvent.SAVE_SHELF)
                                    onToggleFavorite(item)
                                },
                                onClearError = onClearError,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        }

                        val safeGutter = hingeWidthDp.coerceAtLeast(20.dp)
                        Spacer(modifier = Modifier.width(safeGutter / 2))
                        VerticalDivider(
                            thickness = 0.5.dp,
                            color = colors.borderSubtle,
                            modifier = Modifier.fillMaxHeight()
                        )
                        Spacer(modifier = Modifier.width(safeGutter / 2))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StageModeUnderlineTab(
                                    label = stringResource(id = R.string.stage_mode_liner),
                                    selected = wideRightMode == StageMode.LINER_NOTES,
                                    onClick = { wideRightMode = StageMode.LINER_NOTES },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("stage_tab_liner")
                                )
                                val upNextTitle = stringResource(id = R.string.stage_mode_up_next)
                                val upNextLabel = if (playback.upcomingItems.isNotEmpty()) {
                                    stringResource(
                                        id = R.string.count_paren_format,
                                        upNextTitle,
                                        playback.upcomingItems.size
                                    )
                                } else {
                                    upNextTitle
                                }
                                StageModeUnderlineTab(
                                    label = upNextLabel,
                                    selected = wideRightMode == StageMode.UP_NEXT,
                                    onClick = { wideRightMode = StageMode.UP_NEXT },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("stage_tab_up_next")
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            AnimatedContent(
                                targetState = wideRightMode,
                                transitionSpec = {
                                    fadeIn(tween(Cut33Motion.REDUCED_FADE_MS)) togetherWith
                                        fadeOut(tween(Cut33Motion.REDUCED_FADE_MS))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                label = "stage_wide_right_content"
                            ) { rightMode ->
                                if (rightMode == StageMode.LINER_NOTES) {
                                    Cut33Theme(darkTheme = linerEffectiveDarkTheme) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(Cut33Theme.shapes.control)
                                                .background(Cut33Theme.colors.bgCanvas.copy(alpha = 0.92f))
                                                .padding(horizontal = 16.dp)
                                        ) {
                                            StageLinerNotesContent(item = item)
                                        }
                                    }
                                } else {
                                    StageUpNextContent(
                                        currentItem = item,
                                        upcomingItems = playback.upcomingItems,
                                        onJumpToQueueIndex = onJumpToQueueIndex,
                                        onMoveQueueItem = onMoveQueueItem,
                                        onRemoveQueueItem = onRemoveQueueItem
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Contenido central compacto (Atril / Libreto / A Continuación)
                    AnimatedContent(
                        targetState = activeMode,
                        transitionSpec = {
                            fadeIn(tween(Cut33Motion.REDUCED_FADE_MS)) togetherWith
                                fadeOut(tween(Cut33Motion.REDUCED_FADE_MS))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        label = "stage_mode_content"
                    ) { mode ->
                        when (mode) {
                            StageMode.STAND -> {
                                StageStandContent(
                                    uiState = uiState,
                                    playbackProgressFlow = playbackProgressFlow,
                                    item = item,
                                    reducedMotion = reducedMotion,
                                    onTogglePlayPause = {
                                        haptics.perform(Cut33HapticEvent.PLAY_PAUSE)
                                        onTogglePlayPause()
                                    },
                                    onSeekTo = onSeekTo,
                                    onSeekBy = onSeekBy,
                                    onSkipToNext = {
                                        haptics.perform(Cut33HapticEvent.SIDE_FLIP_THUD)
                                        onSkipToNext()
                                    },
                                    onSkipToPrevious = {
                                        haptics.perform(Cut33HapticEvent.SIDE_FLIP_THUD)
                                        onSkipToPrevious()
                                    },
                                    onToggleShuffle = onToggleShuffle,
                                    onCycleRepeatMode = onCycleRepeatMode,
                                    onToggleFavorite = {
                                        haptics.perform(Cut33HapticEvent.SAVE_SHELF)
                                        onToggleFavorite(item)
                                    },
                                    onClearError = onClearError,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope
                                )
                            }

                            StageMode.LINER_NOTES -> {
                                StageLinerNotesContent(item = item)
                            }

                            StageMode.UP_NEXT -> {
                                StageUpNextContent(
                                    currentItem = item,
                                    upcomingItems = playback.upcomingItems,
                                    onJumpToQueueIndex = onJumpToQueueIndex,
                                    onMoveQueueItem = onMoveQueueItem,
                                    onRemoveQueueItem = onRemoveQueueItem
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Selector de 3 modos inferiores (Atril · Libreto & Notas · A Continuación)
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StageModeUnderlineTab(
                            label = stringResource(id = R.string.stage_mode_stand),
                            selected = activeMode == StageMode.STAND,
                            onClick = { activeMode = StageMode.STAND },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stage_tab_stand")
                        )
                        StageModeUnderlineTab(
                            label = stringResource(id = R.string.stage_mode_liner),
                            selected = activeMode == StageMode.LINER_NOTES,
                            onClick = { activeMode = StageMode.LINER_NOTES },
                            modifier = Modifier
                                .weight(1.25f)
                                .testTag("stage_tab_liner")
                        )
                        val upNextTitle = stringResource(id = R.string.stage_mode_up_next)
                        val upNextLabel = if (playback.upcomingItems.isNotEmpty()) {
                            stringResource(
                                id = R.string.count_paren_format,
                                upNextTitle,
                                playback.upcomingItems.size
                            )
                        } else {
                            upNextTitle
                        }
                        StageModeUnderlineTab(
                            label = upNextLabel,
                            selected = activeMode == StageMode.UP_NEXT,
                            onClick = { activeMode = StageMode.UP_NEXT },
                            modifier = Modifier
                                .weight(1.25f)
                                .testTag("stage_tab_up_next")
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun StageStandContent(
    uiState: PlayerUiState,
    playbackProgressFlow: StateFlow<PlaybackProgress>,
    item: PlayableItem,
    reducedMotion: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSkipToNext: () -> Unit,
    onSkipToPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    onToggleFavorite: () -> Unit,
    onClearError: () -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?
) {
    val playback = uiState.playback
    val colors = Cut33Theme.colors
    val jumpBackLabel = stringResource(id = R.string.stage_jump_back_10)
    val jumpForwardLabel = stringResource(id = R.string.stage_jump_forward_10)
    var doubleTapHint by remember(item.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(doubleTapHint) {
        if (doubleTapHint != null) {
            delay(650L)
            doubleTapHint = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val maxSquareSide = minOf(maxWidth * 0.84f, maxHeight).coerceAtLeast(120.dp)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .size(maxSquareSide)
                        .pointerInput(item.id, playback.isLiveStream) {
                            if (!playback.isLiveStream) {
                                detectTapGestures(
                                    onDoubleTap = { offset ->
                                        val third = size.width / 3f
                                        when {
                                            offset.x < third -> {
                                                onSeekBy(-10_000L)
                                                doubleTapHint = jumpBackLabel
                                            }
                                            offset.x > third * 2f -> {
                                                onSeekBy(10_000L)
                                                doubleTapHint = jumpForwardLabel
                                            }
                                        }
                                    }
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                Cut33Artwork(
                    artworkUrl = item.artworkUrl,
                    streamType = item.type,
                    size = null,
                    contentDescription = item.title,
                    placeholderMemoryCacheKey = item.artworkUrl,
                    maxDecodePx = 900,
                    modifier = Modifier
                        .fillMaxSize()
                        .cut33SharedElement(
                            key = Cut33SharedKeys.miniStageArtwork(item.id),
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            reducedMotion = reducedMotion
                        )
                )

                doubleTapHint?.let { hint ->
                    Box(
                        modifier = Modifier
                            .clip(Cut33Theme.shapes.control)
                            .background(colors.bgElevated.copy(alpha = 0.9f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = hint,
                            style = Cut33Theme.typography.archiveMono,
                            color = colors.inkPrimary
                        )
                    }
                }
            }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = Cut33Theme.typography.albumTitle,
                    color = colors.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.cut33SharedTitleBounds(
                        key = Cut33SharedKeys.miniStageTitle(item.id),
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        reducedMotion = reducedMotion
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${item.catalogCode} · ${item.subtitle}",
                    style = Cut33Theme.typography.bodyUI,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Cut33IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("full_player_shelf_button")
            ) {
                Icon(
                    painter = painterResource(
                        id = if (uiState.isCurrentFavorite) Cut33Icons.ShelfSaved else Cut33Icons.Shelf
                    ),
                    contentDescription = stringResource(
                        id = if (uiState.isCurrentFavorite) R.string.shelf_remove else R.string.shelf_save
                    ),
                    tint = if (uiState.isCurrentFavorite) colors.accentVermilion else colors.inkPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        playback.errorMessage?.let { errorMsg ->
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(Cut33Theme.shapes.control)
                    .background(colors.bgSurface1)
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                    .testTag("full_player_error_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(id = Cut33Icons.SignalPath),
                    contentDescription = null,
                    tint = colors.semanticDanger,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = errorMsg,
                    style = Cut33Theme.typography.bodyUI,
                    color = colors.inkPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Cut33IconButton(
                    onClick = onClearError,
                    size = 48.dp,
                    modifier = Modifier.testTag("full_player_error_dismiss")
                ) {
                    Icon(
                        painter = painterResource(id = Cut33Icons.Close),
                        contentDescription = stringResource(id = R.string.error_dismiss),
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (playback.isLiveStream) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(Cut33Theme.shapes.control)
                    .background(colors.bgSurface1)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LiveBadge(compact = false, animate = true)
                Text(
                    text = stringResource(id = R.string.player_continuous_stream),
                    style = Cut33Theme.typography.bodyUI,
                    color = colors.inkSecondary
                )
            }
        } else {
            StageScrubberWithTimecodes(
                itemId = item.id,
                isBuffering = playback.isBuffering,
                seekprintEnabled = uiState.audioPreferences.seekprintEnabled,
                progressFlow = playbackProgressFlow,
                onSeekTo = onSeekTo
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Cut33IconButton(
                    onClick = onToggleShuffle,
                    enabled = !playback.isLiveStream,
                    modifier = Modifier.testTag("full_player_shuffle_button")
                ) {
                    Icon(
                        painter = painterResource(id = Cut33Icons.Shuffle),
                        contentDescription = stringResource(id = R.string.stage_shuffle_desc),
                        tint = if (playback.shuffleEnabled) colors.accentVermilion else colors.inkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Cut33IconButton(
                    onClick = onSkipToPrevious,
                    enabled = playback.hasPrevious || !playback.isLiveStream,
                    size = 52.dp,
                    modifier = Modifier.testTag("full_player_prev_button")
                ) {
                    Icon(
                        painter = painterResource(id = Cut33Icons.SkipPrevious),
                        contentDescription = stringResource(id = R.string.player_previous),
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                StagePlayPauseButton(
                    isPlaying = playback.isActivelyPlayingOrBuffering,
                    isBuffering = playback.isBuffering,
                    onClick = onTogglePlayPause
                )

                Cut33IconButton(
                    onClick = onSkipToNext,
                    enabled = playback.hasNext,
                    size = 52.dp,
                    modifier = Modifier.testTag("full_player_next_button")
                ) {
                    Icon(
                        painter = painterResource(id = Cut33Icons.SkipNext),
                        contentDescription = stringResource(id = R.string.player_next),
                        tint = if (playback.hasNext) colors.inkPrimary else colors.inkMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(26.dp)
                    )
                }

                Box(contentAlignment = Alignment.TopEnd) {
                    Cut33IconButton(
                        onClick = onCycleRepeatMode,
                        enabled = !playback.isLiveStream,
                        modifier = Modifier.testTag("full_player_repeat_button")
                    ) {
                        Icon(
                            painter = painterResource(id = Cut33Icons.Repeat),
                            contentDescription = stringResource(id = R.string.stage_repeat_desc),
                            tint = if (playback.repeatMode != Player.REPEAT_MODE_OFF) {
                                colors.accentVermilion
                            } else {
                                colors.inkSecondary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (playback.repeatMode == Player.REPEAT_MODE_ONE) {
                        Text(
                            text = "1",
                            style = Cut33Theme.typography.archiveMono,
                            color = colors.accentVermilion,
                            modifier = Modifier.padding(top = 6.dp, end = 6.dp)
                        )
                    }
                }
            }
        }

        if (!playback.isLiveStream) {
            Spacer(modifier = Modifier.height(6.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(Cut33Theme.shapes.control)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = { onSeekBy(-10_000L) }
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("stage_jump_back_10"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(id = R.string.stage_jump_back_10),
                            style = Cut33Theme.typography.archiveMono,
                            color = colors.inkSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(Cut33Theme.shapes.control)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = { onSeekBy(10_000L) }
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("stage_jump_forward_10"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(id = R.string.stage_jump_forward_10),
                            style = Cut33Theme.typography.archiveMono,
                            color = colors.inkSecondary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StageLinerNotesContent(item: PlayableItem) {
    val colors = Cut33Theme.colors
    val meta = item.metadata

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 18.dp)
            .testTag("stage_liner_notes_content")
    ) {
        Text(
            text = "${item.catalogCode} · ${item.legalSourceName.uppercase(Locale.ROOT)}",
            style = Cut33Theme.typography.archiveMono,
            color = colors.accentVermilionTx
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = item.title,
            style = Cut33Theme.typography.albumTitle,
            color = colors.inkPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = item.subtitle,
            style = Cut33Theme.typography.editorialLead,
            color = colors.inkSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
        Spacer(modifier = Modifier.height(16.dp))

        val description = meta.description
            ?.replace(Regex("https?://\\S+"), "")
            ?.replace(Regex("[ \\t]+\\n"), "\n")
            ?.replace(Regex("\\n{3,}"), "\n\n")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        if (description != null) {
            Text(
                text = description,
                style = Cut33Theme.typography.editorialBody,
                color = colors.inkPrimary
            )
        } else {
            Text(
                text = stringResource(id = R.string.detail_no_author_notes),
                style = Cut33Theme.typography.editorialBody.copy(fontStyle = FontStyle.Italic),
                color = colors.inkSecondary
            )
        }

        val creditChips = buildList {
            meta.releaseDate?.takeIf { it.isNotBlank() }?.let { add(it.take(10)) }
            meta.genre?.takeIf { it.isNotBlank() }?.let { add(it) }
            meta.mood?.takeIf { it.isNotBlank() }?.let { add(it) }
            meta.country?.takeIf { it.isNotBlank() }?.let { add(it) }
            meta.tags.take(6).forEach { add("#$it") }
        }

        if (creditChips.isNotEmpty()) {
            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                creditChips.forEach { entry ->
                    Text(
                        text = entry,
                        style = Cut33Theme.typography.archiveMono,
                        color = colors.inkOnSurface2,
                        modifier = Modifier
                            .clip(Cut33Theme.shapes.control)
                            .background(colors.bgSurface2)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StageUpNextContent(
    currentItem: PlayableItem,
    upcomingItems: List<Pair<Int, PlayableItem>>,
    onJumpToQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit
) {
    val colors = Cut33Theme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 12.dp)
            .testTag("stage_up_next_content")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(Cut33Theme.shapes.control)
                .background(colors.bgSurface1)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Cut33Artwork(
                artworkUrl = currentItem.artworkUrl,
                streamType = currentItem.type,
                size = 44.dp,
                contentDescription = currentItem.title,
                placeholderMemoryCacheKey = currentItem.artworkUrl
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentItem.title,
                    style = Cut33Theme.typography.trackTitle,
                    color = colors.accentVermilionTx,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = currentItem.subtitle,
                    style = Cut33Theme.typography.bodyUI,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val activeLocale = LocalContext.current.cut33ActiveLocale()
        Text(
            text = stringResource(id = R.string.label_up_next).uppercase(activeLocale),
            style = Cut33Theme.typography.labelUI,
            color = colors.inkMuted
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (upcomingItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(id = R.string.queue_empty),
                    style = Cut33Theme.typography.bodyUI,
                    color = colors.inkSecondary
                )
            }
        } else {
            val firstUpcomingIndex = upcomingItems.first().first
            val lastUpcomingIndex = upcomingItems.last().first

            LazyColumn(
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(
                    items = upcomingItems,
                    key = { (idx, item) -> "${idx}_${item.id}" },
                    contentType = { "up_next_item" }
                ) { (queueIndex, queuedItem) ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { onJumpToQueueIndex(queueIndex) }
                                )
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Cut33Artwork(
                                artworkUrl = queuedItem.artworkUrl,
                                streamType = queuedItem.type,
                                size = 40.dp,
                                contentDescription = queuedItem.title,
                                placeholderMemoryCacheKey = queuedItem.artworkUrl
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = queuedItem.title,
                                    style = Cut33Theme.typography.trackTitle,
                                    color = colors.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = queuedItem.subtitle,
                                    style = Cut33Theme.typography.bodyUI,
                                    color = colors.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Cut33IconButton(
                                onClick = { onMoveQueueItem(queueIndex, queueIndex - 1) },
                                enabled = queueIndex > firstUpcomingIndex,
                                size = 48.dp
                            ) {
                                Icon(
                                    painter = painterResource(id = Cut33Icons.ChevronUp),
                                    contentDescription = stringResource(id = R.string.queue_move_up),
                                    tint = if (queueIndex > firstUpcomingIndex) colors.inkPrimary else colors.inkMuted.copy(alpha = 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Cut33IconButton(
                                onClick = { onMoveQueueItem(queueIndex, queueIndex + 1) },
                                enabled = queueIndex < lastUpcomingIndex,
                                size = 48.dp
                            ) {
                                Icon(
                                    painter = painterResource(id = Cut33Icons.ChevronDown),
                                    contentDescription = stringResource(id = R.string.queue_move_down),
                                    tint = if (queueIndex < lastUpcomingIndex) colors.inkPrimary else colors.inkMuted.copy(alpha = 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Cut33IconButton(
                                onClick = { onRemoveQueueItem(queueIndex) },
                                size = 48.dp
                            ) {
                                Icon(
                                    painter = painterResource(id = Cut33Icons.Close),
                                    contentDescription = stringResource(id = R.string.queue_remove_item),
                                    tint = colors.inkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                    }
                }
            }
        }
    }
}

@Composable
private fun StagePlayPauseButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    onClick: () -> Unit
) {
    val colors = Cut33Theme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val focusRingColor = colors.borderStrong

    val pulseAlpha = if (isBuffering) {
        val pulseTransition = rememberInfiniteTransition(label = "stage_play_buffer")
        val animatedAlpha by pulseTransition.animateFloat(
            initialValue = 0.15f,
            targetValue = 0.40f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700),
                repeatMode = RepeatMode.Reverse
            ),
            label = "stage_play_alpha"
        )
        animatedAlpha
    } else {
        0f
    }

    val bgColor = if (isPressed) {
        colors.accentVermilion.shiftOklabLightness(-0.06f)
    } else {
        colors.accentVermilion
    }

    Box(
        modifier = Modifier
            .size(64.dp)
            .graphicsLayer {
                val s = if (isPressed) 0.975f else 1f
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                if (isFocused) {
                    val gap = 2.dp.toPx()
                    val stroke = 2.dp.toPx()
                    val r = 6.dp.toPx()
                    drawRoundRect(
                        color = focusRingColor,
                        topLeft = Offset(-gap, -gap),
                        size = Size(size.width + gap * 2, size.height + gap * 2),
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(width = stroke)
                    )
                }
            }
            .clip(Cut33Theme.shapes.control)
            .background(bgColor)
            .drawBehind {
                if (isBuffering) {
                    drawRect(color = colors.inkOnAccent.copy(alpha = pulseAlpha))
                }
            }
            .focusable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag("full_player_play_pause_button"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(
                id = if (isPlaying) Cut33Icons.PauseFilled else Cut33Icons.PlayFilled
            ),
            contentDescription = stringResource(
                id = if (isPlaying) R.string.action_pause else R.string.action_play
            ),
            tint = colors.inkOnAccent,
            modifier = Modifier.size(30.dp)
        )
    }
}

@Composable
private fun StageScrubberWithTimecodes(
    itemId: String,
    isBuffering: Boolean,
    seekprintEnabled: Boolean,
    progressFlow: StateFlow<PlaybackProgress>,
    onSeekTo: (Long) -> Unit
) {
    val colors = Cut33Theme.colors
    val progress by progressFlow.collectAsStateWithLifecycle()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ElSurcoScrubber(
                positionMs = progress.positionMs,
                durationMs = progress.durationMs,
                onSeekTo = onSeekTo,
                isBuffering = isBuffering,
                seekprintEnabled = seekprintEnabled,
                seedKey = itemId,
                modifier = Modifier.testTag("full_player_scrubber")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDurationMs(progress.positionMs),
                    style = Cut33Theme.typography.archiveMono,
                    color = colors.inkMuted
                )
                Text(
                    text = formatDurationMs(progress.durationMs),
                    style = Cut33Theme.typography.archiveMono,
                    color = colors.inkMuted
                )
            }
        }
    }
}

@Composable
private fun StageModeUnderlineTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = Cut33Theme.colors
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = Cut33Theme.typography.trackTitle,
            color = if (selected) colors.inkPrimary else colors.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(vertical = 10.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (selected) colors.accentVermilion else androidx.compose.ui.graphics.Color.Transparent)
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
