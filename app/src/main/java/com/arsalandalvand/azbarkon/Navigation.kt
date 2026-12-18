package com.arsalandalvand.azbarkon

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arsalandalvand.azbarkon.ui.theme.VazirmatnFontFamily

enum class AppDestinations(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "امروز", Icons.Filled.Home, Icons.Outlined.Home),
    ALL_POEMS("all_poems", "گنجینه", Icons.Filled.LibraryBooks, Icons.Outlined.LibraryBooks),
    PRACTICE("practice", "تمرین", Icons.Filled.School, Icons.Outlined.School),
    SUGGESTIONS("suggestions", "کشف", Icons.Filled.Explore, Icons.Outlined.Explore),
    PROFILE("profile", "من", Icons.Filled.Person, Icons.Outlined.Person)
}

@Composable
fun AppBottomNavigation(
    currentScreen: String,
    onScreenSelected: (String) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp
    ) {
        AppDestinations.entries.forEach { screen ->
            val isSelected = currentScreen == screen.route ||
                (screen == AppDestinations.PROFILE && currentScreen in listOf("tags", "notes_list"))

            NavigationBarItem(
                icon = {
                    Icon(
                        imageVector = if (isSelected) screen.selectedIcon else screen.unselectedIcon,
                        contentDescription = screen.title
                    )
                },
                label = {
                    Text(
                        text = screen.title,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = VazirmatnFontFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 11.sp
                        )
                    )
                },
                selected = isSelected,
                onClick = { onScreenSelected(screen.route) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}