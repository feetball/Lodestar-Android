package net.kuecker.lodestar.features.aim

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import net.kuecker.lodestar.features.mount.MountHudCard
import net.kuecker.lodestar.theme.LocalPalette
import kotlin.math.min

/** The HUD's text grows with the system font size up to this factor, as Dynamic Type stops at xxxLarge on iOS. */
private const val MAXIMUM_FONT_SCALE = 1.3f

/** The readout does not grow wider than this in a wide layout. */
private val WIDE_READOUT_WIDTH = 420.dp

/** Distance of the level gauge from the top of a tall layout, when the status chips fit above it in one row. */
private val LEVEL_GAUGE_TOP_INSET = 84.dp

/** The space kept between the status chips and the level gauge below them. */
private val LEVEL_GAUGE_CLEARANCE = 6.dp

/** The button that puts the panels away: at least the size of a touch target, like the buttons of the bar. */
private val PANEL_TOGGLE_SIZE = 48.dp

/** How long the panels take to slide away or back. */
private const val PANEL_SLIDE_MS = 250

/**
 * The heads-up display over the sky: status chips, the target and how to reach it, the level gauge and the controls.
 *
 * The whole display is laid out for the orientation the phone is clamped in and turned with it, in quarter turns, so
 * its text reads upright for the photographer; a phone clamped sideways gets a wide layout. The sky itself and the big
 * arrow stay in the phone's own screen axes. It keeps clear of display cutouts.
 */
@Composable
internal fun GuidanceHUD(
    model: AimViewModel,
    onSheet: (AimSheet) -> Unit,
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, min(density.fontScale, MAXIMUM_FONT_SCALE))) {
        BoxWithConstraints(
            modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        ) {
            // A sideways HUD is laid out in the swapped size and turned back into the screen. A change of rotation
            // fades the old layout out and the new one in.
            AnimatedContent(
                targetState = model.hudRotation,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = { fadeIn(tween(ROTATION_FADE_MS)) togetherWith fadeOut(tween(ROTATION_FADE_MS)) },
                label = "GuidanceHUD rotation",
            ) { rotation ->
                val layoutSize = if (rotation.swapsAxes) DpSize(maxHeight, maxWidth) else DpSize(maxWidth, maxHeight)
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Box(Modifier.requiredSize(layoutSize).rotate(rotation.degrees.toFloat())) {
                        AimHUDLayout(model, onSheet, isActive, rotation, isWide = layoutSize.width > layoutSize.height)
                    }
                }
            }
        }
    }
}

private const val ROTATION_FADE_MS = 200

/**
 * The HUD's content for a given shape: controls under the readout in a tall layout, beside it in a wide one.
 *
 * The cards and the buttons can be put away with the round button at the lower left of the free space (they cover
 * the reticle on a small phone, with large text or with the time bar open); the chips, the level gauge and the arrow
 * stay.
 */
@Composable
private fun AimHUDLayout(
    model: AimViewModel,
    onSheet: (AimSheet) -> Unit,
    isActive: Boolean,
    rotation: AimHUDRotation,
    isWide: Boolean,
) {
    val palette = LocalPalette.current
    CompositionLocalProvider(LocalContentColor provides palette.primaryText) {
        Box(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)) {
            if (isWide) WideLayout(model, onSheet, isActive, rotation) else TallLayout(model, onSheet, isActive, rotation)
        }
    }
}

@Composable
private fun TallLayout(model: AimViewModel, onSheet: (AimSheet) -> Unit, isActive: Boolean, rotation: AimHUDRotation) {
    // The chips wrap to more rows on a narrow screen, and the Starlink chip joins them: the gauge goes below them.
    var chipsHeight by remember { mutableIntStateOf(0) }
    val gaugeTop = maxOf(LEVEL_GAUGE_TOP_INSET, with(LocalDensity.current) { chipsHeight.toDp() } + LEVEL_GAUGE_CLEARANCE)
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // The same 8 dp apart as in the column around it, so wrapping the chips moves nothing.
            Column(Modifier.onSizeChanged { chipsHeight = it.height }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AimStatusChips(model, onSheet)
            }
            // The free space, with the button that puts the panels away in its lower left corner, left of the arrow.
            // It is drawn even when the space is too low for it, over the chips, as that is when the panels cover the
            // most.
            Box(Modifier.weight(1f)) {
                AimPanelToggle(model, Modifier.align(Alignment.BottomStart))
            }
            AnimatedVisibility(
                visible = !model.isPanelHidden,
                enter = slideInVertically(tween(PANEL_SLIDE_MS)) { it } + fadeIn(tween(PANEL_SLIDE_MS)),
                exit = slideOutVertically(tween(PANEL_SLIDE_MS)) { it } + fadeOut(tween(PANEL_SLIDE_MS)),
                label = "Aim panels",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // The readout is the top of the stack of panels; the arrow keeps its distance readout clear of it.
                    // A layout that is fading out after a turn of the HUD, or panels sliding away, must not publish a
                    // stale place.
                    AimReadout(
                        model, onSheet, isActive,
                        Modifier.onGloballyPositioned {
                            if (model.hudRotation == rotation && !model.isPanelHidden) model.hudPanels = it.boundsInRoot()
                        },
                    )
                    MountHudCard(model.guidanceTarget)
                    AimTimeBar(model, onSheet)
                    AimControlsBar(model, onSheet)
                }
            }
        }
        // Below the chips and clear of the arrow around the reticle.
        AimLevelGauge(model, isActive, Modifier.align(Alignment.TopEnd).padding(top = gaugeTop))
    }
}

@Composable
private fun WideLayout(model: AimViewModel, onSheet: (AimSheet) -> Unit, isActive: Boolean, rotation: AimHUDRotation) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween) {
        Column(
            Modifier.weight(1f, fill = false).widthIn(max = WIDE_READOUT_WIDTH).fillMaxHeight().padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AimStatusChips(model, onSheet)
            Box(Modifier.weight(1f)) {
                AimPanelToggle(model, Modifier.align(Alignment.BottomStart))
            }
            AnimatedVisibility(
                visible = !model.isPanelHidden,
                enter = slideInVertically(tween(PANEL_SLIDE_MS)) { it } + fadeIn(tween(PANEL_SLIDE_MS)),
                exit = slideOutVertically(tween(PANEL_SLIDE_MS)) { it } + fadeOut(tween(PANEL_SLIDE_MS)),
                label = "Aim panels",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AimReadout(
                        model, onSheet, isActive,
                        Modifier.onGloballyPositioned { if (model.hudRotation == rotation) model.hudPanels = null },
                    )
                    MountHudCard(model.guidanceTarget)
                    AimTimeBar(model, onSheet)
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AimLevelGauge(model, isActive)
            AnimatedVisibility(
                visible = !model.isPanelHidden,
                enter = slideInHorizontally(tween(PANEL_SLIDE_MS)) { it } + fadeIn(tween(PANEL_SLIDE_MS)),
                exit = slideOutHorizontally(tween(PANEL_SLIDE_MS)) { it } + fadeOut(tween(PANEL_SLIDE_MS)),
                label = "Aim controls",
            ) {
                AimControlsBar(model, onSheet, axis = Orientation.Vertical)
            }
        }
    }
}

/**
 * The round button that puts the cards and the buttons of the Aim screen away, so the reticle and the sky under them
 * can be seen, and brings them back: a chevron pointing the way they will go. Laid out at its own size even when the
 * space it is given is lower, and then reaches up out of it.
 */
@Composable
private fun AimPanelToggle(model: AimViewModel, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val isHidden = model.isPanelHidden
    val description = if (isHidden) "Show controls" else "Hide controls"
    Box(
        modifier
            .wrapContentHeight(Alignment.Bottom, unbounded = true)
            .size(PANEL_TOGGLE_SIZE)
            .clip(CircleShape)
            .background(palette.surface.copy(alpha = AIM_PANEL_ALPHA), CircleShape)
            .border(0.75.dp, palette.stroke, CircleShape)
            .clickable(
                onClickLabel = if (isHidden) "bring back the target card and the buttons"
                               else "put the target card and the buttons away",
                role = Role.Button,
                onClick = model::togglePanel,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (isHidden) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
            contentDescription = null,
            tint = palette.accent,
        )
    }
}
