package com.aurelia.study.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aurelia.study.ui.common.PlaceholderScreen
import com.aurelia.study.ui.deadlines.DeadlinesScreen
import com.aurelia.study.ui.library.LibraryScreen
import com.aurelia.study.ui.pdf.PdfViewerScreen
import com.aurelia.study.ui.profiles.ProfilesScreen
import com.aurelia.study.ui.settings.SettingsScreen
import com.aurelia.study.ui.settings.ThemePickerScreen
import com.aurelia.study.ui.today.TodayScreen

private data class BottomItem(val route: String, val label: String)

private val bottomItems = listOf(
    BottomItem("today", "Today"),
    BottomItem("library", "Library"),
    BottomItem("calendar", "Calendar"),
    BottomItem("focus", "Focus"),
    BottomItem("settings", "Settings"),
)

@Composable
fun AppNavigation() {
    val navController = rememberNavController()

    Scaffold(
        bottomBar = { AppBottomBar(navController) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        NavHost(
            navController = navController,
            startDestination = "today",
            modifier = Modifier.padding(paddingValues),
        ) {
            composable("today") {
                TodayScreen(
                    onManageDeadlines = { navController.navigate("deadlines") },
                    onOpenProfiles = { navController.navigate("profiles") },
                )
            }
            composable("deadlines") {
                DeadlinesScreen(onBack = { navController.popBackStack() })
            }
            composable("subjects") {
                PlaceholderScreen("Subjects", "Subjects, folders, tags and resources will live here.")
            }
            composable("library") {
                LibraryScreen(
                    onOpenResource = { id -> navController.navigate("pdf/$id") },
                )
            }
            composable("pdf/{resourceId}") { entry ->
                PdfViewerScreen(
                    resourceId = entry.arguments?.getString("resourceId").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
            composable("calendar") {
                PlaceholderScreen("Calendar", "Exams, deadlines and goal target dates will live here.")
            }
            composable("focus") {
                PlaceholderScreen("Focus", "Pomodoro timer and completed sessions will live here.")
            }
            composable("settings") {
                SettingsScreen(onNavigate = { route -> navController.navigate(route) })
            }
            composable("theme_picker") {
                ThemePickerScreen(onBack = { navController.popBackStack() })
            }
            composable("profiles") {
                ProfilesScreen()
            }
            composable("weekly") {
                PlaceholderScreen("Weekly summary", "Check-ins, focus time and subject progress.")
            }
            composable("flashcards") {
                PlaceholderScreen("Flashcards", "Cards and the Again / Hard / Good / Easy review queue.")
            }
            composable("backup") {
                PlaceholderScreen("Backup & restore", "Copy your workspace folder to back everything up.")
            }
        }
    }
}

@Composable
private fun AppBottomBar(navController: NavHostController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        bottomItems.forEach { item ->
            val selected = currentRoute == item.route ||
                (item.route == "today" && currentRoute == "deadlines")
            NavigationBarItem(
                selected = selected,
                onClick = {
                    navController.navigate(item.route) {
                        popUpTo("today") { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Text(item.label.first().toString()) },
                label = { Text(item.label) },
            )
        }
    }
}
