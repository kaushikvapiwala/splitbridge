package com.splitbridge

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.splitbridge.ui.AuditScreen
import com.splitbridge.ui.BatchesScreen
import com.splitbridge.ui.ChatScreen
import com.splitbridge.ui.InboxScreen
import com.splitbridge.ui.ReviewScreen
import com.splitbridge.ui.SettingsScreen
import com.splitbridge.ui.SubmitScreen

sealed class Screen(val route: String, val label: String, val icon: @Composable () -> Unit) {
    object Inbox : Screen("inbox", "Inbox", { Icon(Icons.Default.Inbox, contentDescription = null) })
    object Batches : Screen("batches", "Batches", { Icon(Icons.Default.Layers, contentDescription = null) })
    object Submit : Screen("submit", "Submit", { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) })
    object Audit : Screen("audit", "Audit", { Icon(Icons.Default.History, contentDescription = null) })
    object Chat : Screen("chat", "Chat", { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) })
}

val navItems = listOf(
    Screen.Inbox,
    Screen.Batches,
    Screen.Submit,
    Screen.Audit,
    Screen.Chat,
)

@Composable
fun SplitBridgeApp() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    MaterialTheme {
        Surface {
            Scaffold(
                bottomBar = {
                    NavigationBar {
                        navItems.forEach { screen ->
                            NavigationBarItem(
                                icon = screen.icon,
                                label = { Text(screen.label) },
                                selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                                onClick = {
                                    navController.navigate(screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = Screen.Inbox.route,
                    modifier = Modifier.padding(innerPadding)
                ) {
                    composable(Screen.Inbox.route) { InboxScreen(navController) }
                    composable(Screen.Batches.route) { BatchesScreen(navController) }
                    composable(Screen.Submit.route) { SubmitScreen(navController) }
                    composable(Screen.Audit.route) { AuditScreen(navController) }
                    composable(Screen.Chat.route) { ChatScreen(navController) }
                    
                    composable("review/{transactionId}") { backStackEntry ->
                        val transactionId = backStackEntry.arguments?.getString("transactionId").orEmpty()
                        ReviewScreen(navController, transactionId)
                    }
                    composable("settings") { SettingsScreen(navController) }
                }
            }
        }
    }
}
