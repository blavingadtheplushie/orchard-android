package ink.blavingad.orchard.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

private data class Destination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

private val destinations = listOf(
    Destination(Routes.HOME, "Home", Icons.Outlined.SpaceDashboard, Icons.Rounded.SpaceDashboard),
    Destination(Routes.ACTIVITY, "Activity", Icons.Outlined.Bolt, Icons.Rounded.Bolt),
    Destination(Routes.SETTINGS, "Settings", Icons.Outlined.Settings, Icons.Rounded.Settings),
)

@Composable
fun OrchardBottomBar(currentRoute: String?, onNavigate: (String) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        destinations.forEach { d ->
            val selected = currentRoute == d.route
            NavigationBarItem(
                selected = selected,
                onClick = { if (!selected) onNavigate(d.route) },
                icon = { Icon(if (selected) d.selectedIcon else d.icon, contentDescription = null) },
                label = { Text(d.label) },
            )
        }
    }
}
