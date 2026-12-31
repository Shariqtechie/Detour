package app.linksheet.compose.insets

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Window insets for scaffold content.
 *
 * The content stays above the system bars. It also stays above the system gesture area when the
 * navigation bar is hidden, and it keeps a small bottom space when no bar or gesture area is
 * reported, so the last item does not touch the screen edge.
 */
@Composable
fun rememberSafeContentWindowInsets(): WindowInsets {
    val minBottom = with(LocalDensity.current) { 16.dp.roundToPx() }
    val contentInsets = ScaffoldDefaults.contentWindowInsets
    val gestureInsets = WindowInsets.mandatorySystemGestures
    return remember(contentInsets, gestureInsets, minBottom) {
        BottomPaddedWindowInsets(contentInsets, gestureInsets, minBottom)
    }
}

private class BottomPaddedWindowInsets(
    private val base: WindowInsets,
    private val gestures: WindowInsets,
    private val minBottom: Int,
) : WindowInsets {
    override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int =
        base.getLeft(density, layoutDirection)

    override fun getTop(density: Density): Int = base.getTop(density)

    override fun getRight(density: Density, layoutDirection: LayoutDirection): Int =
        base.getRight(density, layoutDirection)

    override fun getBottom(density: Density): Int =
        maxOf(base.getBottom(density), gestures.getBottom(density), minBottom)
}
