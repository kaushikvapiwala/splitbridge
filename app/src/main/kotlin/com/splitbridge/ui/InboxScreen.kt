package com.splitbridge.ui

import androidx.compose.foundation.clickable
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
fun InboxScreen(navController: NavController, vm: AppViewModel = hiltViewModel()) {
  val txs by vm.transactions.collectAsState()

  Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Button(onClick = { vm.refresh() }) { Text("Refresh") }
      Button(onClick = { navController.navigate("settings") }) { Text("Settings") }
      Button(onClick = { navController.navigate("audit") }) { Text("Audit") }
    }

    Text("Inbox", style = MaterialTheme.typography.titleLarge)

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      items(txs) { tx ->
        Row(
          modifier =
            Modifier
              .clickable { navController.navigate("review/${tx.id}") }
              .padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(tx.payee ?: "(unknown)", style = MaterialTheme.typography.titleMedium)
            Text("Date: ${tx.date}  Amount: ${tx.amountMilliunits}")
            if (!tx.memo.isNullOrBlank()) Text(tx.memo!!)
          }
        }
      }
    }
  }
}
