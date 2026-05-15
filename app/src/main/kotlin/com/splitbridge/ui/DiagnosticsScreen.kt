package com.splitbridge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.splitbridge.domain.usecase.DiagnosticCheck
import com.splitbridge.domain.usecase.DiagnosticStatus

@Composable
fun DiagnosticsScreen(navController: NavController, vm: AppViewModel = hiltViewModel()) {
  val result by vm.diagnostics.collectAsState()
  val running by vm.isRunningDiagnostics.collectAsState()

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = "Core MVP",
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.primary,
    )

    Button(
      modifier = Modifier.fillMaxWidth(),
      enabled = !running,
      onClick = { vm.runCoreDiagnostics() },
    ) {
      Text(if (running) "Running..." else "Run Core Diagnostics")
    }

    if (result == null) {
      Text(
        text = "Connect OAuth accounts and save a YNAB budget ID in Settings, then run diagnostics.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    result?.let {
      DiagnosticCard(it.ynab)
      DiagnosticCard(it.splitwise)
      DiagnosticCard(it.modelProbe)
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Historic Context",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = it.contextSummary,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    }
  }
}

@Composable
private fun DiagnosticCard(check: DiagnosticCheck) {
  val color =
    when (check.status) {
      DiagnosticStatus.SUCCESS -> MaterialTheme.colorScheme.primary
      DiagnosticStatus.FAILURE -> MaterialTheme.colorScheme.error
      DiagnosticStatus.SKIPPED -> MaterialTheme.colorScheme.secondary
    }

  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = check.name,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = check.status.name,
        style = MaterialTheme.typography.labelMedium,
        color = color,
      )
      Text(
        text = check.message,
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }
}
