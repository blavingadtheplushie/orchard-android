package ink.blavingad.orchard.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive bottom navigation bar: Projects / Activity / Settings
 * with springy icon scale on selection.
 */
@Composable
fun OrchardBottomBar(
    currentRoute: String?,
    onProjects: () -> Unit,
    onActivity: () -> Unit,
    onSettings: () -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        BottomDestination(
            selected = currentRoute == Routes.PROJECTS,
            onClick = onProjects,
            unselectedIcon = { Icon(Icons.Outlined.Folder, contentDescription = null) },
            selectedIcon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
            label = "Projects",
        )
        BottomDestination(
            selected = currentRoute == Routes.ACTIVITY,
            onClick = onActivity,
            unselectedIcon = { Icon(Icons.Outlined.History, contentDescription = null) },
            selectedIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
            label = "Activity",
        )
        BottomDestination(
            selected = currentRoute == Routes.SETTINGS,
            onClick = onSettings,
            unselectedIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
            selectedIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
            label = "Settings",
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BottomDestination(
    selected: Boolean,
    onClick: () -> Unit,
    unselectedIcon: @Composable () -> Unit,
    selectedIcon: @Composable () -> Unit,
    label: String,
) {
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.15f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "iconScale",
    )
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(34.dp)
                    .scale(iconScale),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                if (selected) selectedIcon() else unselectedIcon()
            }
        },
        label = { Text(label) },
    )
}
