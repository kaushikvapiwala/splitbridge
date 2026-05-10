package com.splitynab

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.splitynab.ui.AuditScreen
import com.splitynab.ui.InboxScreen
import com.splitynab.ui.ReviewScreen
import com.splitynab.ui.SettingsScreen

@Composable
fun SplitYnabApp() {
  val navController = rememberNavController()

  MaterialTheme {
    Surface(modifier = Modifier) {
      NavHost(navController = navController, startDestination = "inbox") {
        composable("inbox") { InboxScreen(navController) }
        composable("review/{transactionId}") { backStackEntry ->
          val transactionId = backStackEntry.arguments?.getString("transactionId").orEmpty()
          ReviewScreen(navController, transactionId)
        }
        composable("settings") { SettingsScreen(navController) }
        composable("audit") { AuditScreen(navController) }
      }
    }
  }
}

