package com.efina.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.dp
import com.efina.app.ui.theme.rememberHaptics
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.efina.app.ui.theme.EfinaCorners
import com.efina.app.ui.theme.EfinaMotion
import com.efina.app.ui.theme.Haptic
import com.efina.app.ui.theme.rememberHaptics

/** One tab in the dock or rail. */
data class DockItem(val route: String, val icon: ImageVector, val label: String)

/** The width at which the dock becomes a rail (design.md §11). */
const val WIDE_LAYOUT_BREAKPOINT_DP = 600

/**
 * Vertical space the floating dock occupies, for anything drawn in the same corner.
 *
 * 52dp items + 6dp container padding above and below + 12dp float inset + the
 * navigation-bar inset. Anything placed by a Scaffold slot (FAB, snackbar) is laid out
 * inside the NavHost and therefore under the dock, which is an overlay — each of those
 * needs this offset, and hardcoding it in four places is how the FAB and the badge both
 * ended up hidden.
 */
val DockClearance = 78.dp

/**
 * Shared dock visibility for the phone shell.
 *
 * The dock is an overlay in EfinaAppRoot, so it cannot see a tab's list-state.
 * Each tab screen calls [BindDockToList] with its own `LazyListState`; scrolling
 * down hides the dock, scrolling up (or reaching the top) brings it back.
 * Hysteresis stops it flickering on a resting thumb.
 */
object DockVisibility {
    val visible = mutableStateOf(true)
}

@Composable
fun BindDockToList(listState: LazyListState) {
    LaunchedEffect(listState) {
        DockVisibility.visible.value = true
        var lastPos = -1
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collectLatest { (index, offsetPx) ->
                // Item heights vary; a large stride keeps position monotonic enough
                // for direction detection without reading layoutInfo every frame.
                val pos = index * 10_000 + offsetPx
                if (pos == lastPos) return@collectLatest
                when {
                    index == 0 && offsetPx < 48 -> DockVisibility.visible.value = true
                    lastPos >= 0 && pos > lastPos + 48 -> DockVisibility.visible.value = false
                    lastPos >= 0 && pos < lastPos - 16 -> DockVisibility.visible.value = true
                }
                lastPos = pos
            }
    }
}

/**
 * Floating pill dock, per design.md §7.3's "Pill (default)".
 *
 * An overlay rather than `Scaffold.bottomBar`: the spec insets it 12dp above the system
 * bar with content scrolling underneath, and a bottomBar slot would reserve that space
 * instead of letting the list run behind it.
 *
 * Only the selected tab shows its label. Five labelled tabs do not fit a 320dp screen,
 * and the expanding capsule is the point of this style.
 */
@Composable
fun FloatingDock(
    items: List<DockItem>,
    currentRoute: String?,
    onSelect: (DockItem) -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true
) {
    // Slides down out of the way on scroll-down, returns on scroll-up. The spec
    // collapses to an instant snap when animations are disabled, so the
    // "Disable animations" setting still holds. Translation (not layout offset)
    // keeps content padding stable: DockClearance space stays reserved.
    val hideOffset by animateDpAsState(
        targetValue = if (visible) 0.dp else 104.dp,
        animationSpec = EfinaMotion.spatial(),
        label = "dockHideOffset"
    )
    Surface(
        shape = EfinaCorners.pill,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
        modifier = modifier
            .graphicsLayer { translationY = hideOffset.toPx() }
            .navigationBarsPadding()
            .padding(bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                DockTab(
                    item = item,
                    selected = currentRoute == item.route,
                    onClick = { onSelect(item) }
                )
            }
        }
    }
}

@Composable
private fun RowScope.DockTab(item: DockItem, selected: Boolean, onClick: () -> Unit) {
    // Animating the width is why this is hand-built rather than a NavigationBarItem:
    // the capsule has to grow to admit the label, and no stock item does that.
    val capsuleWidth by animateDpAsState(
        targetValue = if (selected) 132.dp else 52.dp,
        animationSpec = EfinaMotion.spatial(),
        label = "dockCapsuleWidth"
    )
    // Selected icon pops from 0.7 to 1.0, per motion-and-assets.md §1.2.
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.7f,
        animationSpec = EfinaMotion.spatial(),
        label = "dockIconScale"
    )
    val tick = rememberHaptics()

    Box(
        modifier = Modifier
            .width(capsuleWidth)
            .height(52.dp)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .clickable {
                tick(Haptic.Selection)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
            )
            if (selected) {
                Spacer4()
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun Spacer4() {
    androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
}

/**
 * Wide-screen navigation, per design.md §7.4: at 600dp the dock becomes a rail, so a
 * tablet does not get a phone dock stretched across the bottom.
 */
@Composable
fun EfinaSideRail(
    items: List<DockItem>,
    currentRoute: String?,
    onSelect: (DockItem) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationRail(modifier = modifier) {
        items.forEach { item ->
            NavigationRailItem(
                selected = currentRoute == item.route,
                onClick = { onSelect(item) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label, maxLines = 1) }
            )
        }
    }
}
