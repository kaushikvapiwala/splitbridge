package com.splitbridge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.splitbridge.domain.port.CategoryRef
import com.splitbridge.domain.port.GroupRef
import com.splitbridge.domain.port.ImportedTransactionRef

@Composable
fun ReviewScreen(
  navController: NavController,
  transactionId: String,
  vm: AppViewModel = hiltViewModel()
) {
  val txs by vm.transactions.collectAsState()
  val categories by vm.categories.collectAsState()
  val groups by vm.availableGroups.collectAsState()
  val tx = txs.firstOrNull { it.id == transactionId }

  var suggestion by remember { mutableStateOf<AppViewModel.ReviewSuggestionUi?>(null) }
  var isLoading by remember { mutableStateOf(true) }

  var selectedCategory by remember { mutableStateOf<CategoryRef?>(null) }
  var selectedGroup by remember { mutableStateOf<GroupRef?>(null) }
  var selectedRatio by remember { mutableStateOf(0.5f) }
  var isSplitEnabled by remember { mutableStateOf(true) }
  var hasAppliedAutoSelection by remember { mutableStateOf(false) }

  LaunchedEffect(transactionId, tx, categories) {
    if (tx == null || categories.isEmpty()) {
        com.splitbridge.core.AppLog.d("ReviewScreen", "LaunchedEffect: tx or categories missing. tx=$tx, cats=${categories.size}")
        return@LaunchedEffect
    }
    if (hasAppliedAutoSelection) return@LaunchedEffect

    isLoading = true
    com.splitbridge.core.AppLog.d("ReviewScreen", "Requesting suggestion for ${tx.payee}")
    val result = vm.buildReviewSuggestion(transactionId)
    suggestion = result

    com.splitbridge.core.AppLog.d("ReviewScreen", "Applying auto-selection logic for ${tx.payee}. Result source: ${result?.result?.source}")

    // Auto-select category from suggestion if available
    result?.result?.proposal?.splits?.firstOrNull()?.let { split ->
        val cat = categories.find { it.id == split.categoryId }
        if (cat != null) {
            selectedCategory = cat
            com.splitbridge.core.AppLog.d("ReviewScreen", "SET selectedCategory: ${cat.name}")
        }
    }

    // Auto-select first group as a default for MVA if not Personal
    if (selectedGroup == null && groups.isNotEmpty()) {
        val grp = groups.firstOrNull { it.id != 0L } ?: groups.firstOrNull()
        selectedGroup = grp
        com.splitbridge.core.AppLog.d("ReviewScreen", "SET selectedGroup: ${grp?.name}")
    }

    isLoading = false
    hasAppliedAutoSelection = true
  }

  ReviewContent(
    tx = tx,
    categories = categories,
    groups = groups,
    selectedCategory = selectedCategory,
    selectedGroup = selectedGroup,
    selectedRatio = selectedRatio,
    isSplitEnabled = isSplitEnabled,
    onCategoryChange = { selectedCategory = it },
    onGroupChange = { selectedGroup = it },
    onRatioChange = { selectedRatio = it },
    onSplitToggle = { isSplitEnabled = it },
    suggestion = suggestion,
    isLoading = isLoading,
    onApprove = {
      if (selectedCategory != null) {
        vm.syncTransaction(
          transactionId = transactionId,
          categoryId = selectedCategory!!.id,
          groupId = if (isSplitEnabled) selectedGroup?.id else null,
          ratio = if (isSplitEnabled) selectedRatio else 1.0f
        )
        navController.popBackStack()
      }
    }
  )
}

@Composable
fun ReviewContent(
  tx: ImportedTransactionRef?,
  categories: List<CategoryRef>,
  groups: List<GroupRef>,
  selectedCategory: CategoryRef?,
  selectedGroup: GroupRef?,
  selectedRatio: Float,
  isSplitEnabled: Boolean,
  onCategoryChange: (CategoryRef) -> Unit,
  onGroupChange: (GroupRef?) -> Unit,
  onRatioChange: (Float) -> Unit,
  onSplitToggle: (Boolean) -> Unit,
  suggestion: AppViewModel.ReviewSuggestionUi?,
  isLoading: Boolean,
  onApprove: () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
  ) {
    if (isLoading) {
      LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }

    Column(
        modifier = Modifier.padding(16.dp),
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
            }
          }
        }

        Text(text = "Review Details", style = MaterialTheme.typography.titleMedium)

        // Category Dropdown
        SelectorField(
          label = "YNAB Category",
          currentValue = when {
              isLoading && selectedCategory == null -> "Thinking..."
              selectedCategory != null -> selectedCategory.name
              suggestion?.text?.startsWith("AI failed") == true -> suggestion.text
              else -> "Select Category"
          },
          options = categories,
          onOptionSelect = onCategoryChange,
          optionLabel = { it.name }
        )

        // Alternative Suggestion Chips
        val alts = suggestion?.result?.proposal?.alternatives ?: emptyList()
        if (alts.isNotEmpty()) {
          Text(text = "AI also suggests:", style = MaterialTheme.typography.labelSmall)
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            alts.forEach { alt ->
              val catId = alt.categoryId
              val cat = categories.find { it.id == catId }
              if (cat != null) {
                AssistChip(
                  onClick = { onCategoryChange(cat) },
                  label = { Text(cat.name, style = MaterialTheme.typography.bodySmall) }
                )
              }
            }
          }
        }

        // Split Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = "Split with Splitwise", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = if (isSplitEnabled) "An expense will be created" else "YNAB only",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = isSplitEnabled, onCheckedChange = onSplitToggle)
        }

        if (isSplitEnabled) {
            // Group Dropdown
            SelectorField(
              label = "Splitwise Group",
              currentValue = selectedGroup?.name ?: "Personal (No Split)",
              options = listOf(null) + groups,
              onOptionSelect = onGroupChange,
              optionLabel = { it?.name ?: "Personal (No Split)" }
            )

            // Ratio Selector
            if (selectedGroup != null) {
              Text(text = "Your Share", style = MaterialTheme.typography.labelMedium)
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.5f to "50/50", 1.0f to "100% (You)", 0.0f to "0% (Them)").forEach { (ratio, label) ->
                  OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onRatioChange(ratio) },
                    shape = MaterialTheme.shapes.medium,
                    colors = if (selectedRatio == ratio)
                        ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        else ButtonDefaults.outlinedButtonColors()
                  ) {
                    Text(label)
                  }
                }
              }
            }
        }

        Button(
          modifier = Modifier.fillMaxWidth(),
          enabled = tx != null && !isLoading && selectedCategory != null,
          onClick = onApprove
        ) {
          Text("Approve & Sync")
        }
    }
  }
}

@Composable
private fun <T> SelectorField(
  label: String,
  currentValue: String,
  options: List<T>,
  onOptionSelect: (T) -> Unit,
  optionLabel: (T) -> String
) {
  var expanded by remember { mutableStateOf(false) }

  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(text = label, style = MaterialTheme.typography.labelMedium)
    Box {
      OutlinedButton(
        modifier = Modifier.fillMaxWidth(),
        onClick = { expanded = true },
        shape = MaterialTheme.shapes.medium
      ) {
        Text(currentValue)
      }
      DropdownMenu(
        expanded = expanded,
        onDismissRequest = { expanded = false }
      ) {
        options.forEach { option ->
          DropdownMenuItem(
            text = { Text(optionLabel(option)) },
            onClick = {
              onOptionSelect(option)
              expanded = false
            }
          )
        }
      }
    }
  }
}
