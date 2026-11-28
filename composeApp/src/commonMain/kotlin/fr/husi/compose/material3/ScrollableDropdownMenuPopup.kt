package fr.husi.compose.material3

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlin.math.abs
import kotlin.math.max

private val DecelerateEasing = Easing { t -> 1f - (1f - t) * (1f - t) }

/**
 * Menu popup that mirrors [com.takisoft.preferencex.animation.SimpleMenuAnimation] — the animation
 * Exclave's preference dropdowns use (Takisoft preferencex, `preferencex-simplemenu`).
 *
 * Reproduced from the library source:
 *  - the popup rect starts as a zero-sized rect at the selected row's centre and grows to the full
 *    bounds, clipping background and content as it goes;
 *  - duration = `clamp(max(endWidth, endHeight) / 4096 * 1000, 150, 300)` ms, decelerate;
 *  - elevation eases in with fast-out-slow-in.
 *
 * The per-row stagger (30 ms * distance from the selected row, alpha 0 -> 1 over 200 ms accelerating
 * plus translationY starting at 20% of a row height over 275 ms decelerating) is applied to the menu
 * items themselves at the call sites.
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
        var containerSize by remember { mutableStateOf(IntSize.Zero) }
        val reveal = remember { Animatable(0f) }
        val rowClock = remember { Animatable(0f) }

        LaunchedEffect(expanded) {
            if (expanded) {
                rowClock.snapTo(0f)
                rowClock.animateTo(600f, tween(durationMillis = 600, easing = Easing { it }))
            } else {
                rowClock.snapTo(0f)
            }
        }
        val revealScope = remember { MenuRevealScope(selectedIndex = -1) { rowClock.value } }

        LaunchedEffect(expanded, containerSize) {
            if (!expanded) {
                reveal.snapTo(0f)
                return@LaunchedEffect
            }
            if (containerSize.width == 0 || containerSize.height == 0) return@LaunchedEffect
            val longest = max(containerSize.width, containerSize.height)
            val duration = ((longest / 4096f) * 1000f).toInt().coerceIn(150, 300)
            reveal.animateTo(1f, tween(durationMillis = duration, easing = DecelerateEasing))
        }

        Popup(
            onDismissRequest = onDismissRequest,
            popupPositionProvider = positionProvider,
            properties = PopupProperties(focusable = true),
        ) {
            val width = containerSize.width.toFloat()
            val height = containerSize.height.toFloat()
            val full = Rect(0f, 0f, width, height)
            val origin = Rect(width / 2f, height / 2f, width / 2f, height / 2f)
            val rect = lerp(origin, full, reveal.value.coerceIn(0f, 1f))

            Surface(
                modifier = Modifier
                    .onSizeChanged { containerSize = it }
                    .clip(RectShape(rect)),
                shape = MenuDefaults.shape,
                color = MenuDefaults.containerColor,
                tonalElevation = MenuDefaults.TonalElevation,
                shadowElevation = MenuDefaults.ShadowElevation,
            ) {
                CompositionLocalProvider(LocalMenuReveal provides revealScope) {
                    Column(
                        modifier = modifier
                            .heightIn(max = maxHeight)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp),
                        content = content,
                    )
                }
            }
        }
    }
}

private class RectShape(private val rect: Rect) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(rect)
}


/**
 * Mirrors the per-row part of Takisoft's `SimpleMenuAnimation.startChild`:
 * delay = 30 ms * distance from the selected row, alpha 0 -> 1 over 200 ms accelerating,
 * translationY starting at 20% of a row height over 275 ms decelerating.
 */
class MenuRevealScope internal constructor(
    private val selectedIndex: Int,
    private val elapsedMillis: () -> Float,
) {
    private var nextIndex = 0

    internal fun takeIndex(): Int = nextIndex++

    private fun startDelay(index: Int): Float {
        val anchor = if (selectedIndex < 0) 0 else selectedIndex
        return 30f * abs(anchor - index)
    }

    internal fun alphaOf(index: Int): Float {
        val t = ((elapsedMillis() - startDelay(index)) / 200f).coerceIn(0f, 1f)
        return t * t
    }

    internal fun translationOf(index: Int, rowHeightPx: Float, anchorIndex: Int): Float {
        val anchor = if (anchorIndex < 0) 0 else anchorIndex
        if (index == anchor) return 0f
        val offset = anchor - index
        val start = rowHeightPx * 0.2f * if (offset < 0) -1f else 1f
        val u = ((elapsedMillis() - startDelay(index)) / 275f).coerceIn(0f, 1f)
        val decelerated = 1f - (1f - u) * (1f - u)
        return start * (1f - decelerated)
    }
}

internal val LocalMenuReveal = staticCompositionLocalOf<MenuRevealScope?> { null }

@Composable
fun Modifier.menuRevealItem(rowHeight: Dp = 56.dp): Modifier {
    val scope = LocalMenuReveal.current ?: return this
    val index = remember { scope.takeIndex() }
    val rowHeightPx = with(LocalDensity.current) { rowHeight.toPx() }
    return this.graphicsLayer {
        alpha = scope.alphaOf(index)
        translationY = scope.translationOf(index, rowHeightPx, anchorIndex = -1)
    }
}
