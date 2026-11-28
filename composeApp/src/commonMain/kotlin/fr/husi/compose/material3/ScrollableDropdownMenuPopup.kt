package fr.husi.compose.material3

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

/**
 * Menu popup without the container scale animation.
 *
 * Material3's [androidx.compose.material3.DropdownMenuPopup] scales the container 0.8 -> 1.0
 * around the anchor corner, which squashes the text for ~200 ms and reads as a "stamp" popping
 * out. AppCompat's `PopupMenu` — what Exclave uses — only cross-fades (`abc_popup_enter`:
 * alpha 0 -> 1, 150 ms, decelerate); the menu appears at its final size, undistorted.
 *
 * This mirrors that: fade only, no scale, no translation.
 */
private val DecelerateEasing = Easing { t -> 1f - (1f - t) * (1f - t) }

@Composable
fun ScrollableDropdownMenuPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val safeDrawing = WindowInsets.safeDrawing
    val maxHeight = with(density) {
        val insets = safeDrawing.getTop(density) + safeDrawing.getBottom(density)
        (windowHeight - insets).toDp() - 48.dp
    }.coerceAtLeast(96.dp)

    val positionProvider = MenuDefaults.rememberDropdownMenuPopupPositionProvider(
        MenuAnchorPosition.Below,
    )
    val expandedState = remember { MutableTransitionState(false) }
    expandedState.targetState = expanded

    if (expandedState.currentState || expandedState.targetState) {
        val fadeSpec = tween<Float>(durationMillis = 150, easing = DecelerateEasing)
        Popup(
            onDismissRequest = onDismissRequest,
            popupPositionProvider = positionProvider,
            properties = PopupProperties(focusable = true),
        ) {
            AnimatedVisibility(
                visibleState = expandedState,
                enter = fadeIn(animationSpec = fadeSpec),
                exit = fadeOut(animationSpec = fadeSpec),
            ) {
                Surface(
                    shape = MenuDefaults.shape,
                    color = MenuDefaults.containerColor,
                    tonalElevation = MenuDefaults.TonalElevation,
                    shadowElevation = MenuDefaults.ShadowElevation,
                ) {
                    Column(
                        modifier = modifier
                            .heightIn(max = maxHeight)
                            .clip(MenuDefaults.shape)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp),
                        content = content,
                    )
                }
            }
        }
    }
}
