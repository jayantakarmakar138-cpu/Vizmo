package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.VizmoOrange

enum class VizmoFormFactor {
    MOBILE,
    TABLET_DESKTOP,
    SMART_TV
}

data class VizmoLayoutMetrics(
    val formFactor: VizmoFormFactor,
    val gridColumns: Int,
    val useSidebar: Boolean,
    val sidebarWidthDp: Int,
    val horizontalPaddingDp: Int,
    val cardSpacingDp: Int,
    val maxContentWidthDp: Int,
    val isTvHighContrast: Boolean,
    val useTheaterWatchMode: Boolean
)

/**
 * Resolves Vizmo's multi-platform responsive breakpoints:
 * - Mobile (< 768dp): Single-column feed with bottom navigation bar.
 * - Tablet & Laptop/Desktop (768dp - 1440dp): Collapsible YouTube-style left sidebar +
 *   3-column (768..1199dp) or 4-column (1200..1440dp) grid + centered watch theater mode.
 * - Smart TV / Large Screens (> 1440dp): High-contrast, large-card 4-column grid with
 *   generous padding, wider sidebar, and high-visibility D-Pad focus rings.
 */
fun resolveVizmoLayoutMetrics(
    widthDp: Int,
    isSidebarExpanded: Boolean
): VizmoLayoutMetrics {
    return when {
        widthDp < 768 -> VizmoLayoutMetrics(
            formFactor = VizmoFormFactor.MOBILE,
            gridColumns = 1,
            useSidebar = false,
            sidebarWidthDp = 0,
            horizontalPaddingDp = 0,
            cardSpacingDp = 12,
            maxContentWidthDp = 768,
            isTvHighContrast = false,
            useTheaterWatchMode = false
        )
        widthDp <= 1440 -> VizmoLayoutMetrics(
            formFactor = VizmoFormFactor.TABLET_DESKTOP,
            gridColumns = if (widthDp >= 1200) 4 else 3,
            useSidebar = true,
            sidebarWidthDp = if (isSidebarExpanded) 224 else 76,
            horizontalPaddingDp = 20,
            cardSpacingDp = 18,
            maxContentWidthDp = 1440,
            isTvHighContrast = false,
            useTheaterWatchMode = true
        )
        else -> VizmoLayoutMetrics(
            formFactor = VizmoFormFactor.SMART_TV,
            gridColumns = 4,
            useSidebar = true,
            sidebarWidthDp = if (isSidebarExpanded) 248 else 88,
            horizontalPaddingDp = 36,
            cardSpacingDp = 26,
            maxContentWidthDp = 1920,
            isTvHighContrast = true,
            useTheaterWatchMode = true
        )
    }
}

/**
 * Adds Smart TV Remote (D-Pad) and desktop keyboard focus navigation with a bold,
 * unmistakable focus outline and subtle scale elevation whenever an element is focused.
 */
@Composable
fun Modifier.vizmoFocusHighlight(
    shape: Shape = RoundedCornerShape(14.dp),
    isTvMode: Boolean = false,
    focusRingColor: Color = VizmoOrange,
    onActivate: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    addFocusable: Boolean = false
): Modifier {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = when {
            isFocused && isTvMode -> 1.035f
            isFocused -> 1.015f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 130),
        label = "VizmoFocusScale"
    )
    val ringWidth = if (isTvMode) 3.dp else 2.5.dp

    return this
        .then(if (isFocused) Modifier.zIndex(4f) else Modifier)
        .scale(scale)
        .then(
            if (isFocused) {
                Modifier
                    .shadow(
                        elevation = if (isTvMode) 14.dp else 6.dp,
                        shape = shape,
                        ambientColor = focusRingColor.copy(alpha = 0.45f),
                        spotColor = focusRingColor.copy(alpha = 0.55f)
                    )
                    .border(
                        width = ringWidth,
                        color = focusRingColor,
                        shape = shape
                    )
            } else {
                Modifier
            }
        )
        .onFocusChanged { focusState ->
            isFocused = focusState.isFocused
        }
        .onPreviewKeyEvent { keyEvent ->
            if (keyEvent.type == KeyEventType.KeyDown) {
                when (keyEvent.key) {
                    Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> {
                        if (onActivate != null) {
                            onActivate()
                            true
                        } else {
                            false
                        }
                    }
                    Key.Escape, Key.Back -> {
                        if (onBack != null) {
                            onBack()
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            } else {
                false
            }
        }
        .then(if (addFocusable) Modifier.focusable() else Modifier)
}
