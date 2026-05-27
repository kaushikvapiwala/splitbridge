package com.splitbridge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.splitbridge.domain.port.ImportedTransactionRef
import com.splitbridge.domain.port.CategoryRef

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
  navController: NavController,
  txs: List<ImportedTransactionRef>,
  syncStatuses: Map<String, String>, // transactionId -> status
  suggestions: Map<String, AppViewModel.ReviewSuggestionUi>,
  categories: List<CategoryRef>,
  isRefreshing: Boolean,
  onRefresh: () -> Unit,
  onApprove: (String, String) -> Unit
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

      items(txs, key = { it.id }) { tx ->
        val status = syncStatuses[tx.id]
        val suggestion = suggestions[tx.id]
        val suggestedCategoryId = suggestion?.result?.proposal?.splits?.firstOrNull()?.categoryId
        val suggestedCategoryName = categories.find { it.id == suggestedCategoryId }?.name

        val dismissState = rememberSwipeToDismissBoxState(
          confirmValueChange = {
            if (it == SwipeToDismissBoxValue.EndToStart) {
              if (suggestedCategoryId != null) {
                onApprove(tx.id, suggestedCategoryId)
                true
              } else {
                false
              }
            } else {
              false
            }
          }
        )

        SwipeToDismissBox(
          state = dismissState,
          enableDismissFromStartToEnd = false,
          backgroundContent = {
            val color = if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
              MaterialTheme.colorScheme.primaryContainer
            } else {
              Color.Transparent
            }
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(color)
                .padding(horizontal = 20.dp),
              contentAlignment = Alignment.CenterEnd
            ) {
              Icon(
                Icons.Default.Check,
                contentDescription = "Approve",
                tint = MaterialTheme.colorScheme.onPrimaryContainer
              )
            }
          }
        ) {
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
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = "$${tx.amountMilliunits / 1000.0}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                  )

                  when (status) {
                      "PENDING" -> {
                          Row(verticalAlignment = Alignment.CenterVertically) {
                              CircularProgressIndicator(
                                  modifier = Modifier.size(16.dp),
                                  strokeWidth = 2.dp,
                                  color = MaterialTheme.colorScheme.primary
                              )
                              Spacer(Modifier.padding(2.dp))
                              Text("Syncing...", style = MaterialTheme.typography.labelSmall)
                          }
                      }
                      "FAILED" -> {
                          Row(verticalAlignment = Alignment.CenterVertically) {
                              Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                              Spacer(Modifier.padding(2.dp))
                              Text("Failed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                          }
                      }
                      else -> {
                          SuggestionChip(
                            onClick = { },
                            label = {
                              Text(
                                text = suggestedCategoryName ?: "Review Needed",
                                style = MaterialTheme.typography.labelSmall
                              )
                            },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                              containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                            ),
                            border = null
                          )
                      }
                  }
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
      }

      if (txs.isEmpty() && !isRefreshing) {
        item {
          Column(
            modifier = Modifier
              .fillParentMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Text(
              text = "No transactions found for yesterday.",
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(bottom = 16.dp)
            )
            androidx.compose.material3.Button(onClick = onRefresh) {
              Text("Refresh Now")
            }
          }
        }
      }
    }
  }
}
