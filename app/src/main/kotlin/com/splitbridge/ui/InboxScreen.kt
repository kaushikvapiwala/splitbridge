package com.splitbridge.ui

import androidx.compose.foundation.clickable
import com.splitbridge.domain.port.ImportedTransactionRef
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
  navController: NavController,
  txs: List<ImportedTransactionRef>,
  isRefreshing: Boolean,
  onRefresh: () -> Unit
) {
  PullToRefreshBox(
    isRefreshing = isRefreshing,
    onRefresh = onRefresh,
    modifier = Modifier.fillMaxSize()
  ) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
      item {
        Text(
          text = "Yesterday's Imports",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
      }
      
      items(txs) { tx ->
        Column {
          ListItem(
            headlineContent = { 
              Text(
                tx.payee ?: "(unknown)",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
              ) 
            },
            supportingContent = {
              Column {
                Text(
                  text = tx.date,
                  style = MaterialTheme.typography.bodyMedium
                )
                if (!tx.memo.isNullOrBlank()) {
                  Text(
                    text = tx.memo!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            },
            trailingContent = {
              Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                Text(
                  text = "$${tx.amountMilliunits / 1000.0}",
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.secondary,
                  fontWeight = FontWeight.Bold
                )
                SuggestionChip(
                  onClick = { },
                  label = { 
                    Text(
                      text = "High Confidence", // This would be dynamic in real impl
                      style = MaterialTheme.typography.labelSmall
                    ) 
                  },
                  colors = SuggestionChipDefaults.suggestionChipColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                  ),
                  border = null
                )
              }
            },
            modifier = Modifier
              .clickable { navController.navigate("review/${tx.id}") }
              .fillMaxWidth()
          )
          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant
          )
        }
      }
      
      if (txs.isEmpty() && !isRefreshing) {
        item {
          Text(
            text = "No transactions found for yesterday.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp)
          )
        }
      }
    }
  }
}
