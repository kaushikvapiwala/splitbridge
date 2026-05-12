package com.splitbridge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.splitbridge.core.ServiceLocator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(navController: NavController) {
  val services = ServiceLocator
  services.init(navController.context.applicationContext)

  var ynabToken by remember { mutableStateOf("") }
  var budgetId by remember { mutableStateOf("") }
  var ccAccountId by remember { mutableStateOf("") }

  var splitwiseApiKey by remember { mutableStateOf("") }
  var splitwiseGroupId by remember { mutableStateOf("") }
  var spouseUserId by remember { mutableStateOf("") }
  val scope = rememberCoroutineScope()

  LaunchedEffect(Unit) {
    ynabToken = services.settingsStore.ynabToken.first() ?: ""
    budgetId = services.settingsStore.ynabBudgetId.first() ?: ""
    ccAccountId = services.settingsStore.ynabCreditCardAccountId.first() ?: ""

    splitwiseApiKey = services.settingsStore.splitwiseApiKey.first() ?: ""
    splitwiseGroupId = (services.settingsStore.splitwiseGroupId.first() ?: 0L).toString()
    spouseUserId = (services.settingsStore.splitwiseSpouseUserId.first() ?: 0L).toString()
  }

  Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Button(onClick = { navController.popBackStack() }) { Text("Back") }
    }

    Text("Settings", style = MaterialTheme.typography.titleLarge)

    OutlinedTextField(value = ynabToken, onValueChange = { ynabToken = it }, label = { Text("YNAB token") })
    OutlinedTextField(value = budgetId, onValueChange = { budgetId = it }, label = { Text("YNAB budgetId") })
    OutlinedTextField(
      value = ccAccountId,
      onValueChange = { ccAccountId = it },
      label = { Text("YNAB creditCardAccountId") },
    )

    OutlinedTextField(
      value = splitwiseApiKey,
      onValueChange = { splitwiseApiKey = it },
      label = { Text("Splitwise API key (scaffold)") },
    )
    OutlinedTextField(
      value = splitwiseGroupId,
      onValueChange = { splitwiseGroupId = it },
      label = { Text("Splitwise groupId") },
    )
    OutlinedTextField(
      value = spouseUserId,
      onValueChange = { spouseUserId = it },
      label = { Text("Spouse userId") },
    )

    Button(
      onClick = {
        scope.launch {
          services.settingsStore.setYnabToken(ynabToken.trim())
          services.settingsStore.setYnabBudgetId(budgetId.trim())
          services.settingsStore.setYnabCreditCardAccountId(ccAccountId.trim())
          services.settingsStore.setSplitwiseApiKey(splitwiseApiKey.trim())
          services.settingsStore.setSplitwiseGroupId(splitwiseGroupId.toLongOrNull() ?: 0L)
          services.settingsStore.setSplitwiseSpouseUserId(spouseUserId.toLongOrNull() ?: 0L)
        }
      }
    ) {
      Text("Save")
    }

    Text(
      "Security note: this scaffold uses Preferences DataStore. Consider encrypting tokens (EncryptedSharedPreferences) before daily use.",
      style = MaterialTheme.typography.bodySmall,
    )
  }
}
