package fe.linksheet.activity.bottomsheet.compat.m3fix

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.linksheet.compose.debugBorder
import app.linksheet.m3sheet.androidx.compose.material3_1_5_0_rc01.ModalBottomSheet
import app.linksheet.m3sheet.androidx.compose.material3_1_5_0_rc01.SheetState
import app.linksheet.m3sheet.androidx.compose.material3_1_5_0_rc01.SheetValue
import app.linksheet.m3sheet.androidx.compose.material3_1_5_0_rc01.rememberModalBottomSheetState
import kotlin.math.roundToInt


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun M3FixModalBottomSheetApi30(
    modifier: Modifier = Modifier,
    contentModifier: Modifier,
    debug: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    isBlackTheme: Boolean = isSystemInDarkTheme(),
    sheetState: SheetState = rememberModalBottomSheetState(),
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    liftForKeyboard: Boolean = false,
    hide: () -> Unit,
    sheetContent: @Composable (Modifier) -> Unit = {},
) {
    val targetWidth = BottomSheetDefaults.SheetMaxWidth
    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerSize.height

    val imeBottom = WindowInsets.ime.getBottom(density)
    val navigationBarBottom = WindowInsets.navigationBars.getBottom(density)
    val statusBarTop = WindowInsets.statusBars.getTop(density)

    // Height of the sheet while it rests on the bottom of the window. It is only sampled while the
    // sheet is not lifted, so the lift can never feed back into its own clamp
    var restingHeight by remember { mutableStateOf(0) }
    val liftSafetyMargin = with(density) { 24.dp.roundToPx() }
    val maxLift =
        (windowHeight - restingHeight - statusBarTop - liftSafetyMargin).coerceAtLeast(0)
    val targetLift = if (liftForKeyboard) minOf(imeBottom, maxLift) else 0
    val lift by animateFloatAsState(
        targetValue = targetLift.toFloat(),
        animationSpec = tween(durationMillis = 220),
        label = "sheetKeyboardLift",
    )
    // Whatever the lift does not cover is padded inside the sheet instead, so the field and its
    // buttons stay visible even when the sheet is too tall to move all the way up
    val contentBottomPadding =
        (maxOf(navigationBarBottom, imeBottom) - lift).coerceAtLeast(0f)

    ModalBottomSheet(
        modifier = modifier
            .onSizeChanged {
                if (imeBottom == 0 && lift < 1f) restingHeight = it.height
            }
            .offset { IntOffset(0, -lift.roundToInt()) }
            .debugBorder(debug, 1.dp, Color.Cyan),
        sheetMaxWidth = targetWidth,
        containerColor = containerColor,
        shape = shape,
        scrimColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0f),
        sheetState = sheetState,
//        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        contentWindowInsets = { WindowInsets(0.dp, 0.dp, 0.dp, 0.dp) },
//        windowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
//        windowInsets = androidx.compose.material3.fix.BottomSheetDefaults.windowInsets,
//        windowInsets =  WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
//        windowInsets = if (landscape) WindowInsets.systemBars else WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
        onDismissRequest = hide
    ) {
//        sheetContent(contentModifier)
        Box(modifier = Modifier.padding(bottom = with(density) { contentBottomPadding.toDp() })) {
            sheetContent(contentModifier)
        }
    }
}

@Preview(
    showSystemUi = true,
    showBackground = true,
    device = Devices.AUTOMOTIVE_1024p,
    apiLevel = 35
)
@Preview(showSystemUi = true, showBackground = true, device = Devices.PIXEL_7, apiLevel = 35)
private annotation class OrientationPreviewsApi30

@OptIn(ExperimentalMaterial3Api::class)
@OrientationPreviewsApi30
@Composable
private fun M3FixModalBottomSheetApi30Preview() {
    val state = rememberModalBottomSheetState(initialValue = SheetValue.Expanded)
    M3FixModalBottomSheetApi30(
        contentModifier = Modifier,
        debug = true,
        containerColor = Color.Red,
        sheetState = state,
        hide = {},
        sheetContent = {
            Box(
                modifier = Modifier
                    .border(1.dp, Color.Blue)
            ) {
                Text(text = "Outer box")
            }
        }
    )
}
