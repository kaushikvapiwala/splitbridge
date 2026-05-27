package com.splitbridge.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.splitbridge.auth.OAuthProvider
import com.splitbridge.core.ServiceLocator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(navController: NavController, vm: AppViewModel = hiltViewModel()) {
  val services = ServiceLocator
  services.init(navController.context.applicationContext)

  val isBootstrapping by vm.isBootstrapping.collectAsState()
  var budgetId by remember { mutableStateOf("") }
  var status by remember { mutableStateOf("") }
  val scope = rememberCoroutineScope()
  val context = LocalContext.current

  LaunchedEffect(Unit) {
    budgetId = services.settingsStore.ynabBudgetId.first() ?: ""
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(16.dp)
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    Text(
      text = "Connections",
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.primary
    )

    Button(
      modifier = Modifier.fillMaxWidth(),
      onClick = {
        scope.launch {
          runCatching { services.oauthManager.authorizationUri(OAuthProvider.YNAB) }
            .onSuccess { uri -> context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            .onFailure { status = it.message ?: "Unable to start YNAB authorization." }
        }
      },
    ) {
      Text("Connect YNAB")
    }

    Button(
      modifier = Modifier.fillMaxWidth(),
      onClick = {
        scope.launch {
          runCatching { services.oauthManager.authorizationUri(OAuthProvider.SPLITWISE) }
            .onSuccess { uri -> context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            .onFailure { status = it.message ?: "Unable to start Splitwise authorization." }
        }
      },
    ) {
      Text("Connect Splitwise")
    }

    Text(
      text = "Configuration",
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.primary
    )

    OutlinedTextField(
      value = budgetId,
      onValueChange = { budgetId = it },
      label = { Text("YNAB Budget ID (use 'last-used' for default)") },
      modifier = Modifier.fillMaxWidth()
    )

    val autoCategorizeEnabled by vm.autoCategorizeEnabled.collectAsState()

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = "Auto-Categorize (LLM)", style = MaterialTheme.typography.bodyLarge)
        Text(
          text = "Asynchronously determine categories using on-device AI.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      Switch(
        checked = autoCategorizeEnabled,
        onCheckedChange = { scope.launch { services.settingsStore.setAutoCategorizeEnabled(it) } }
      )
    }

    Button(
      modifier = Modifier.fillMaxWidth(),
      onClick = {
        scope.launch {
          services.settingsStore.setYnabBudgetId(budgetId.trim())
        }
        navController.popBackStack()
      }
    ) {
      Text("Save Settings")
    }

    val merchantContextCount by vm.merchantContextCount.collectAsState()

    Text(
      text = "Context Bootstrap",
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.primary
    )

    Text(
      text = "Active Merchant Memory: $merchantContextCount merchants",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    var showSuccess by remember { mutableStateOf(false) }

    Button(
      modifier = Modifier.fillMaxWidth(),
      enabled = !isBootstrapping,
      onClick = {
        scope.launch {
          vm.bootstrapHistory()
          showSuccess = true
        }
      }
    ) {
      Text(if (isBootstrapping) "Syncing History..." else "Sync YNAB History (6 Months)")
    }

    if (showSuccess) {
      Text(
        text = "Sync successful! AI is now using your YNAB history for suggestions.",
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.bodyMedium
      )
    }

    if (status.isNotBlank()) {
      Text(
        text = status,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error
      )
    }

    Text(
      text = "Security note: OAuth opens the provider consent screen. SplitBridge stores returned access tokens locally on this device and never asks for account passwords or provider app credentials.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}
