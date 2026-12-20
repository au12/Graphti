package com.au12.graphti.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.au12.graphti.theme.LayoutMode
import com.au12.graphti.theme.Layouts
import com.au12.graphti.theme.OneHanded
import com.au12.graphti.theme.Theme

/** Share of the height the desk takes when it slides in from the top. */
const val DESK_SHARE = 0.62f

/** What the layout asks the faceplate to draw. */
class FaceplateSlot(val theme: Theme, val modifier: Modifier, val biasX: Float, val biasY: Float, val mode: LayoutMode)

/**
 * Places the faceplate and the desk for the window: portrait, phone landscape (the derived
 * landscape layout), or docked (a wide, tall window: faceplate and desk side by side).
 * One-handed mode narrows the portrait faceplate toward one side.
 */
@Composable
fun CalculatorLayout(
    theme: Theme,
    oneHanded: OneHanded,
    deskOpen: Boolean,
    onCloseDesk: () -> Unit,
    desk: @Composable () -> Unit,
    faceplate: @Composable (FaceplateSlot) -> Unit,
) {
    val body = Brush.verticalGradient(listOf(parseColor(theme.body.top), parseColor(theme.body.bottom)))
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val mode = LayoutMode.of(maxWidth.value, maxHeight.value, theme)
        if (mode == LayoutMode.DOCKED) {
            val faceW = maxHeight * (theme.width / theme.height)
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxHeight().width(faceW).background(body)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))) {
                    faceplate(FaceplateSlot(theme, Modifier, 0.5f, 0.5f, mode))
                }
                Box(Modifier.weight(1f).fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End))) { desk() }
            }
            return@BoxWithConstraints
        }

        val shown = if (mode == LayoutMode.LANDSCAPE) remember(theme) { Layouts.landscape(theme) } else theme
        val slide by animateFloatAsState(if (deskOpen) 1f else 0f, tween(320), label = "desk")
        val travel = constraints.maxHeight * DESK_SHARE
        if (slide > 0f) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(DESK_SHARE).windowInsetsPadding(WindowInsets.safeDrawing)) { desk() }
        }
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = travel * slide }.background(body).windowInsetsPadding(WindowInsets.safeDrawing)) {
            if (mode == LayoutMode.PORTRAIT && oneHanded != OneHanded.OFF) {
                val left = oneHanded == OneHanded.LEFT
                faceplate(FaceplateSlot(shown, Modifier.fillMaxWidth(ONE_HANDED_WIDTH).align(if (left) Alignment.BottomStart else Alignment.BottomEnd),
                    if (left) 0f else 1f, 1f, mode))
            } else {
                faceplate(FaceplateSlot(shown, Modifier, 0.5f, 0.5f, mode))
            }
            if (deskOpen) {
                // While the desk is open the calculator only listens for a tap to come back.
                Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = onCloseDesk)
                    .semantics { contentDescription = "Back to the calculator" })
            }
        }
    }
}

/** Width of the faceplate in one-handed mode, as a share of the screen. */
const val ONE_HANDED_WIDTH = 0.84f
