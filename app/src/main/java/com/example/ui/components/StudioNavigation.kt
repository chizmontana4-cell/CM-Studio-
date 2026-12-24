package com.example.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.ViewTimeline
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Piano
import androidx.compose.material.icons.outlined.ViewTimeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.StudioTab
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.ElectricAmberSoft
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

private val COMPACT_PRIMARY_TABS = listOf(
    StudioTab.RACK,
    StudioTab.KEYS,
    StudioTab.VOCAL,
    StudioTab.MIX,
    StudioTab.MASTER
)

private fun iconForTab(tab: StudioTab, selected: Boolean): ImageVector = when (tab) {
    StudioTab.RACK -> if (selected) Icons.Filled.GridView else Icons.Outlined.GridView
    StudioTab.KEYS -> if (selected) Icons.Filled.Piano else Icons.Outlined.Piano
    StudioTab.VOCAL -> if (selected) Icons.Filled.Mic else Icons.Outlined.Mic
    StudioTab.SONG -> if (selected) Icons.Filled.ViewTimeline else Icons.Outlined.ViewTimeline
    StudioTab.MIX -> if (selected) Icons.Filled.Equalizer else Icons.Outlined.Equalizer
    StudioTab.MASTER -> if (selected) Icons.Filled.GraphicEq else Icons.Outlined.GraphicEq
    StudioTab.SOUNDS -> if (selected) Icons.Filled.LibraryMusic else Icons.Outlined.LibraryMusic
}

@Composable
fun StudioBottomBar(
    activeTab: StudioTab,
    onSelectTab: (StudioTab) -> Unit
) {
    NavigationBar(
        containerColor = StudioSurface,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets.navigationBars
    ) {
        COMPACT_PRIMARY_TABS.forEach { tab ->
            val selected = tab == activeTab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = iconForTab(tab, selected),
                        contentDescription = tab.label,
                        modifier = Modifier.size(21.dp)
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ElectricAmber,
                    selectedTextColor = ElectricAmber,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted,
                    indicatorColor = ElectricAmberSoft
                ),
                modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
fun StudioNavRail(
    activeTab: StudioTab,
    onSelectTab: (StudioTab) -> Unit
) {
    NavigationRail(
        containerColor = StudioSurface
    ) {
        StudioTab.entries.forEach { tab ->
            val selected = tab == activeTab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = iconForTab(tab, selected),
                        contentDescription = tab.label,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) ElectricAmber else TextPrimary
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = ElectricAmber,
                    unselectedIconColor = TextMuted,
                    indicatorColor = ElectricAmberSoft
                ),
                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
            )
        }
    }
}
