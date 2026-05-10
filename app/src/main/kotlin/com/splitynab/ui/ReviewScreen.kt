package com.splitynab.ui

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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.splitynab.core.ServiceLocator
import com.splitynab.data.TrainingExampleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ReviewScreen(navController: NavController, transactionId: String, vm: AppViewModel = viewModel()) {
  val txs by vm.transactions.collectAsState()
  val categories by vm.categories.collectAsState()
  val tx = txs.firstOrNull { it.id == transactionId }

  var suggestionText by remember { mutableStateOf("Loading...") }
  var questionText by remember { mutableStateOf<String?>(null) }
  var rawSplits by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(transactionId, tx, categories) {
    if (tx == null || categories.isEmpty()) return@LaunchedEffect
    val context = vm.reviewContext(tx)
    val suggestion = ServiceLocator.categorizer.suggest(context, categories)
    questionText = suggestion.question
    rawSplits = suggestion.splits.joinToString(prefix = "[", postfix = "]") {
      """{"categoryId":"${it.categoryId}","amountMilliunits":${it.amountMilliunits}}"""
    }
    suggestionText =
      buildString {
        appendLine("Confidence: ${"%.2f".format(suggestion.confidence)}")
        suggestion.splits.forEach { s -> appendLine("- ${s.categoryId}: ${s.amountMilliunits}") }
      }
  }

  Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Button(onClick = { navController.popBackStack() }) { Text("Back") }
      Button(onClick = { navController.navigate("settings") }) { Text("Settings") }
    }

    Text("Review", style = MaterialTheme.typography.titleLarge)
    Text("Transaction: $transactionId")

    if (tx != null) {
      Text("Payee: ${tx.payeeName ?: "(unknown)"}")
      Text("Date: ${tx.date}")
      Text("Amount (milliunits): ${tx.amount}")
    }

    if (!questionText.isNullOrBlank()) {
      Text("Question: $questionText", style = MaterialTheme.typography.titleMedium)
    }

    Text(suggestionText)

    Button(
      enabled = tx != null && rawSplits != null,
      onClick = {
        val now = System.currentTimeMillis()
        val payee = tx?.payeeName ?: "(unknown)"
        val memo = tx?.memo
        val amt = tx?.amount ?: 0L
        val json = rawSplits ?: "[]"
        val example =
          TrainingExampleEntity(
            payee = payee,
            memo = memo,
            amountMilliunits = amt,
            jsonSplits = json,
            createdAtEpochMs = now,
          )
        // Store as “approved” example. Wiring actual YNAB update + Splitwise creation is next.
        ServiceLocator.init(getApplicationContext(navController))
        val dao = ServiceLocator.db.trainingExampleDao()
        androidx.lifecycle.viewmodel.compose.viewModel<AppViewModel>()
        kotlinx.coroutines.GlobalScope.launch {
          dao.insert(example)
        }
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

private fun getApplicationContext(navController: NavController) =
  navController.context.applicationContext

