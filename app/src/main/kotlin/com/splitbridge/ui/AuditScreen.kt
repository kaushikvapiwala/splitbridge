package com.splitbridge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController

@Composable
fun AuditScreen(navController: NavController, vm: AppViewModel = hiltViewModel()) {
  val audit by vm.audit.collectAsState()

  Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Button(onClick = { navController.popBackStack() }) { Text("Back") }
    }
    Text("Audit log", style = MaterialTheme.typography.titleLarge)

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      items(audit) { row ->
        Column(modifier = Modifier.padding(12.dp)) {
          Text("YNAB: ${row.ynabTransactionId}", style = MaterialTheme.typography.titleMedium)
          Text("Splitwise: ${row.splitwiseExpenseId ?: "(none)"}  Status: ${row.status}")
          if (!row.note.isNullOrBlank()) Text(row.note!!)
        }
      }
    }
  }
}
