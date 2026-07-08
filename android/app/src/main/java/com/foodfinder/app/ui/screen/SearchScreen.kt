package com.foodfinder.app.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.foodfinder.app.ui.component.BudgetInput
import com.foodfinder.app.ui.component.CategoryChips
import com.foodfinder.app.ui.component.DistanceSelector
import com.foodfinder.app.viewmodel.SearchViewModel

@Composable
fun SearchScreen(
    onSearch: (Double, Double, Double, Int, String?) -> Unit,
    viewModel: SearchViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "附近美食",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "按预算找到身边好吃的",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("当前位置", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = uiState.locationText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                TextButton(onClick = { viewModel.fetchLocation() }) {
                    Text("重新定位")
                }
            }
            uiState.locationError?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 0.dp)
                )
            }
        }

        BudgetInput(
            value = uiState.budget,
            onValueChange = { viewModel.setBudget(it) }
        )

        DistanceSelector(
            selected = uiState.radius,
            onSelect = { viewModel.setRadius(it) }
        )

        Text("品类筛选", style = MaterialTheme.typography.titleMedium)
        CategoryChips(
            selected = uiState.category,
            onSelect = { viewModel.setCategory(it) }
        )

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = {
                val state = uiState
                if (viewModel.canSearch()) {
                    onSearch(
                        state.currentLat!!,
                        state.currentLng!!,
                        state.budget.toDouble(),
                        state.radius,
                        state.category
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            enabled = viewModel.canSearch()
        ) {
            Text("找吃的", fontSize = 18.sp)
        }
    }
}
