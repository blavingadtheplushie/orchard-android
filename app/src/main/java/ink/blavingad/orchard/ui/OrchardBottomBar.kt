package ink.blavingad.orchard.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive bottom navigation bar: three destinations
 * (Projects, Activity, Accounts) with the expressive pill indicator
 * and springy icon scale on selection.
 */
@Composable
fun OrchardBottomBar(
    currentRoute: String?,
    onProjects: () -> Unit,
    onActivity: () -> Unit,
    onAccounts: () -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        BottomDestination(
            selected = currentRoute == Routes.PROJECTS,
            onClick = onProjects,
            icon = { Icon(Icons.Outlined.Folder, contentDescription = null) },
            label = "Projects",
        )
        BottomDestination(
            selected = currentRoute == Routes.ACTIVITY,
            onClick = onActivity,
            icon = { Icon(Icons.Outlined.History, contentDescription = null) },
            label = "Activity",
        )
        BottomDestination(
            selected = currentRoute == Routes.ACCOUNTS,
            onClick = onAccounts,
            icon = { Icon(Icons.Outlined.Person, contentDescription = null) },
            label = "Accounts",
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BottomDestination(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    label: String,
) {
    val iconScale by animateDpAsState(
        targetValue = if (selected) 34.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
        label = "iconScale",
    )
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(iconScale)
                    .scale(1f),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                icon()
            }
            // note: NavigationBarItem's own indicator handles the expressive pill
        },
        label = { Text(label) },
    )
}
