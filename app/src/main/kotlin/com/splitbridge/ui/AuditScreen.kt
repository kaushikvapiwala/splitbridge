package com.splitbridge.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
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

@Composable
fun AuditScreen(navController: NavController, vm: AppViewModel = hiltViewModel()) {
  val audit by vm.audit.collectAsState()

  LazyColumn(modifier = Modifier.fillMaxSize()) {
    item {
      Text(
        text = "Activity Log",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
      )
    }

    items(audit) { row ->
      Column {
        ListItem(
          headlineContent = {
            Text(
              text = "YNAB: ${row.ynabTransactionId}",
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.SemiBold
            )
          },
          supportingContent = {
            Column {
              Text(
                text = "Splitwise: ${row.splitwiseExpenseId ?: "Pending"}",
                style = MaterialTheme.typography.bodyMedium
              )
              if (!row.note.isNullOrBlank()) {
                Text(
                  text = row.note!!,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          },
          trailingContent = {
            Text(
              text = row.status.uppercase(),
              style = MaterialTheme.typography.labelSmall,
              color = when (row.status.lowercase()) {
                "completed", "posted" -> MaterialTheme.colorScheme.primary
                "failed" -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.secondary
              }
            )
          }
        )
        HorizontalDivider(
          modifier = Modifier.padding(horizontal = 16.dp),
          thickness = 0.5.dp,
          color = MaterialTheme.colorScheme.outlineVariant
        )
      }
    }

    if (audit.isEmpty()) {
      item {
        Text(
          text = "No audit logs found.",
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.padding(16.dp)
        )
      }
    }
  }
}
