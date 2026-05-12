package com.splitbridge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(16.dp)
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    Text(
      text = "YNAB Configuration",
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.primary
    )
    
    OutlinedTextField(
      value = ynabToken,
      onValueChange = { ynabToken = it },
      label = { Text("Personal Access Token") },
      modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
      value = budgetId,
      onValueChange = { budgetId = it },
      label = { Text("Budget ID") },
      modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
      value = ccAccountId,
      onValueChange = { ccAccountId = it },
      label = { Text("Credit Card Account ID") },
      modifier = Modifier.fillMaxWidth()
    )

    Text(
      text = "Splitwise Configuration",
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.primary
    )

    OutlinedTextField(
      value = splitwiseApiKey,
      onValueChange = { splitwiseApiKey = it },
      label = { Text("API Key") },
      modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
      value = splitwiseGroupId,
      onValueChange = { splitwiseGroupId = it },
      label = { Text("Group ID") },
      modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
      value = spouseUserId,
      onValueChange = { spouseUserId = it },
      label = { Text("Spouse User ID") },
      modifier = Modifier.fillMaxWidth()
    )

    Button(
      modifier = Modifier.fillMaxWidth(),
      onClick = {
        scope.launch {
          services.settingsStore.setYnabToken(ynabToken.trim())
          services.settingsStore.setYnabBudgetId(budgetId.trim())
          services.settingsStore.setYnabCreditCardAccountId(ccAccountId.trim())
          services.settingsStore.setSplitwiseApiKey(splitwiseApiKey.trim())
          services.settingsStore.setSplitwiseGroupId(splitwiseGroupId.toLongOrNull() ?: 0L)
          services.settingsStore.setSplitwiseSpouseUserId(spouseUserId.toLongOrNull() ?: 0L)
        }
        navController.popBackStack()
      }
    ) {
      Text("Save Settings")
    }

    Text(
      text = "Security note: Tokens are stored locally on this device and are never synced.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}
