package fr.husi.compose.material3

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

private val DecelerateEasing = Easing { t -> 1f - (1f - t) * (1f - t) }

private const val RevealDurationMillis = 300
private const val RevealEdgeFraction = 0.3f

/**
 * Menu popup that wipes its content in from the top instead of scaling the whole surface.
 *
 * Material3's [androidx.compose.material3.DropdownMenuPopup] scales the container 0.8 -> 1.0
 * around the anchor corner, which squashes the text for ~200 ms and reads as a "stamp" popping
 * out. Here the container keeps its final geometry and the content is revealed top-down through
 * a soft mask, so the text is never distorted.
 */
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
        val containerAlpha = tween<Float>(durationMillis = 90, easing = DecelerateEasing)
        val reveal by animateFloatAsState(
            targetValue = if (expanded) 1f else 0f,
            animationSpec = tween(durationMillis = RevealDurationMillis, easing = DecelerateEasing),
            label = "menuReveal",
        )
        Popup(
            onDismissRequest = onDismissRequest,
            popupPositionProvider = positionProvider,
            properties = PopupProperties(focusable = true),
        ) {
            AnimatedVisibility(
                visibleState = expandedState,
                enter = fadeIn(animationSpec = containerAlpha),
                exit = fadeOut(animationSpec = containerAlpha),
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
                            .padding(vertical = 8.dp)
                            .wipeReveal(reveal),
                        content = content,
                    )
                }
            }
        }
    }
}

private fun Modifier.wipeReveal(progress: Float): Modifier = drawWithContent {
    drawContent()
    if (progress >= 1f) return@drawWithContent
    val edge = RevealEdgeFraction
    val head = progress.coerceIn(0f, 1f)
    val tail = (progress - edge).coerceIn(0f, 1f)
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color.Black,
            tail to Color.Black,
            head to Color.Transparent,
            1f to Color.Transparent,
        ),
        blendMode = BlendMode.DstIn,
    )
}
