package com.splitbridge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController

@Composable
fun ReviewScreen(navController: NavController, transactionId: String, vm: AppViewModel = hiltViewModel()) {
  val txs by vm.transactions.collectAsState()
  val tx = txs.firstOrNull { it.id == transactionId }

  var suggestionText by remember { mutableStateOf("Loading...") }
  var questionText by remember { mutableStateOf<String?>(null) }
  var rawSplits by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(transactionId, tx) {
    if (tx == null) return@LaunchedEffect
    val suggestion = vm.buildReviewSuggestion(transactionId) ?: return@LaunchedEffect
    questionText = suggestion.question
    rawSplits = suggestion.rawSplits
    suggestionText = suggestion.text
  }

  Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Button(onClick = { navController.popBackStack() }) { Text("Back") }
      Button(onClick = { navController.navigate("settings") }) { Text("Settings") }
    }

    Text("Review", style = MaterialTheme.typography.titleLarge)
    Text("Transaction: $transactionId")

    if (tx != null) {
      Text("Payee: ${tx.payee ?: "(unknown)"}")
      Text("Date: ${tx.date}")
      Text("Amount (milliunits): ${tx.amountMilliunits}")
    }

    if (!questionText.isNullOrBlank()) {
      Text("Question: $questionText", style = MaterialTheme.typography.titleMedium)
    }

    Text(suggestionText)

    Button(
      enabled = tx != null && rawSplits != null,
      onClick = {
        val json = rawSplits ?: return@Button
        vm.approveTrainingExample(transactionId, json)
      },
    ) {
      Text("Approve (stores example)")
    }

    Text(
      "This scaffold stores your approval as a training example. Next: update YNAB splits + create Splitwise expense.",
      style = MaterialTheme.typography.bodySmall,
    )
  }
}
