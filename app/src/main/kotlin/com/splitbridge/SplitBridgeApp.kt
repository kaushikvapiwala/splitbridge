package com.splitbridge

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.hilt.navigation.compose.hiltViewModel
import com.splitbridge.core.ServiceLocator
import com.splitbridge.ui.AppViewModel
import com.splitbridge.ui.InboxScreen
import com.splitbridge.ui.LoginScreen
import com.splitbridge.ui.ReviewScreen
import com.splitbridge.ui.SettingsScreen

sealed class Screen(val route: String, val label: String, val icon: @Composable () -> Unit) {
    object Login : Screen("login", "Login", { Icon(Icons.Default.Build, contentDescription = null) })
    object Inbox : Screen("inbox", "Inbox", { Icon(Icons.Default.Inbox, contentDescription = null) })
}

val navItems = listOf(
    Screen.Inbox,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitBridgeApp() {
    val context = LocalContext.current
    val services = ServiceLocator
    services.init(context.applicationContext)

    val ynabToken by services.settingsStore.ynabToken.collectAsState(initial = "LOADING")
    val splitwiseToken by services.settingsStore.splitwiseAccessToken.collectAsState(initial = "LOADING")

    val isAuthLoaded = ynabToken != "LOADING" && splitwiseToken != "LOADING"
    val isAuthenticated = !ynabToken.isNullOrBlank() && !splitwiseToken.isNullOrBlank() && ynabToken != "LOADING" && splitwiseToken != "LOADING"

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val currentRoute = currentDestination?.route

    // If not loaded yet, show nothing to avoid the flash
    if (!isAuthLoaded) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
        return
    }

    val showAppChrome = currentRoute != null && currentRoute != Screen.Login.route
    val isPrimaryDest = navItems.any { it.route == currentRoute }

    val title = when {
        currentRoute == Screen.Inbox.route -> "Inbox"
        currentRoute == Screen.Login.route -> stringResource(R.string.app_name)
        currentRoute?.startsWith("review") == true -> "Review Transaction"
        currentRoute == "settings" -> "Settings"
        else -> stringResource(R.string.app_name)
    }

    MaterialTheme {
        Surface {
            Scaffold(
                topBar = {
                  if (showAppChrome) {
                    TopAppBar(
                        title = {
                            Text(
                                text = title,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        navigationIcon = {
                            if (!isPrimaryDest) {
                                IconButton(onClick = { navController.popBackStack() }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                }
                            }
                        },
                        actions = {
                            var showMenu by remember { mutableStateOf(false) }

                            IconButton(onClick = { showMenu = !showMenu }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More actions")
                            }

                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Settings") },
                                    onClick = {
                                        showMenu = false
                                        navController.navigate("settings")
                                    }
                                )
                            }
                        }
                    )
                  }
                },
                bottomBar = {
                  if (showAppChrome) {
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
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = if (isAuthenticated) Screen.Inbox.route else Screen.Login.route,
                    modifier = Modifier.padding(innerPadding)
                ) {
                    composable(Screen.Login.route) {
                        LoginScreen(
                            onContinue = {
                                navController.navigate(Screen.Inbox.route) {
                                    popUpTo(Screen.Login.route) { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                        )
                    }
                    composable(Screen.Inbox.route) {
                        val vm: AppViewModel = hiltViewModel()
                        val txs by vm.transactions.collectAsState()
                        val isRefreshing by vm.isRefreshing.collectAsState()
                        val approvedProposals by vm.approvedProposals.collectAsState()
                        val syncStatuses = approvedProposals.associate { it.ynabTransactionId to it.status }
                        val suggestions by vm.suggestions.collectAsState()
                        val categories by vm.categories.collectAsState()

                        InboxScreen(
                            navController = navController, 
                            txs = txs, 
                            syncStatuses = syncStatuses,
                            suggestions = suggestions,
                            categories = categories,
                            isRefreshing = isRefreshing, 
                            onRefresh = { vm.refresh() },
                            onApprove = { txId, catId -> 
                                vm.syncTransaction(txId, catId, null, 1.0f)
                            }
                        )
                    }
                    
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
