package com.sonorastream.app.presentation.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import com.sonorastream.app.presentation.theme.Cut33Motion

object Cut33SharedKeys {
    fun listDetailArtwork(itemId: String): String = "list_detail_artwork_$itemId"
    fun miniStageArtwork(itemId: String): String = "mini_stage_artwork_$itemId"
    fun miniStageTitle(itemId: String): String = "mini_stage_title_$itemId"
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.cut33SharedElement(
    key: String?,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    reducedMotion: Boolean
): Modifier {
    if (key == null || sharedTransitionScope == null || animatedVisibilityScope == null) {
        return this
    }
    val boundsTransform = BoundsTransform { _, _ ->
        Cut33Motion.stageSheetSpec<Rect>(reducedMotion)
    }
    return with(sharedTransitionScope) {
        this@cut33SharedElement.sharedElement(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = animatedVisibilityScope,
            boundsTransform = boundsTransform
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.cut33SharedTitleBounds(
    key: String?,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    reducedMotion: Boolean
): Modifier {
    if (key == null || sharedTransitionScope == null || animatedVisibilityScope == null) {
        return this
    }
    val boundsTransform = BoundsTransform { _, _ ->
        Cut33Motion.stageSheetSpec<Rect>(reducedMotion)
    }
    return with(sharedTransitionScope) {
        this@cut33SharedTitleBounds
            .sharedBounds(
                sharedContentState = rememberSharedContentState(key = key),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = boundsTransform
            )
            .skipToLookaheadSize()
    }
}
