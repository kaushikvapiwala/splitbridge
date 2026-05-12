package com.splitbridge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.splitbridge.domain.port.ImportedTransactionRef

@Composable
fun ReviewScreen(
  navController: NavController, 
  transactionId: String, 
  vm: AppViewModel = hiltViewModel()
) {
  val txs by vm.transactions.collectAsState()
  val tx = txs.firstOrNull { it.id == transactionId }

  var suggestion by remember { mutableStateOf<AppViewModel.ReviewSuggestionUi?>(null) }
  var isLoading by remember { mutableStateOf(true) }

  LaunchedEffect(transactionId, tx) {
    if (tx == null) return@LaunchedEffect
    isLoading = true
    suggestion = vm.buildReviewSuggestion(transactionId)
    isLoading = false
  }

  ReviewContent(
    tx = tx,
    suggestionText = suggestion?.text,
    suggestionQuestion = suggestion?.question,
    isLoading = isLoading,
    onApprove = {
        if (suggestion != null) {
            vm.approveTrainingExample(transactionId, suggestion!!.rawSplits)
            navController.popBackStack()
        }
    }
  )
}

@Composable
fun ReviewContent(
    tx: ImportedTransactionRef?,
    suggestionText: String?,
    suggestionQuestion: String?,
    isLoading: Boolean,
    onApprove: () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    if (tx != null) {
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(
          containerColor = MaterialTheme.colorScheme.surface
        )
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = tx.payee ?: "(unknown)",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = "Amount: $${tx.amountMilliunits / 1000.0}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
          )
          Text(
            text = "Date: ${tx.date}",
            style = MaterialTheme.typography.bodyMedium
          )
          if (!tx.memo.isNullOrBlank()) {
            Text(
              text = tx.memo,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }

    Text(
      text = "Proposal",
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.secondary
    )

    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.secondaryContainer
      )
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isLoading) {
          Text("Generating proposal...")
        } else if (suggestionText != null) {
          if (!suggestionQuestion.isNullOrBlank()) {
            Text(
              text = suggestionQuestion,
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.SemiBold
            )
          }
          Text(
            text = suggestionText,
            style = MaterialTheme.typography.bodyMedium
          )
        } else {
          Text("No suggestion available.")
        }
      }
    }

    Button(
      modifier = Modifier.fillMaxWidth(),
      enabled = tx != null && !isLoading && suggestionText != null,
      onClick = onApprove
    ) {
      Text("Approve Proposal")
    }

    Text(
        text = "Approving this proposal will store it as a training example for the local AI and mark the transaction as ready for the daily rollup.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}
