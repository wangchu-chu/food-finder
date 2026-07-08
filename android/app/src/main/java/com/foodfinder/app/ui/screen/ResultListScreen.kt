package com.foodfinder.app.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.foodfinder.app.ui.component.CategoryChips
import com.foodfinder.app.ui.component.RestaurantCard
import com.foodfinder.app.viewmodel.ResultListViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultListScreen(
    lat: Double,
    lng: Double,
    budget: Double,
    radius: Int,
    initialCategory: String?,
    onRestaurantClick: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: ResultListViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(lat, lng, budget, radius, initialCategory) {
        viewModel.search(lat, lng, budget, radius, initialCategory)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("搜索结果") },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("预算: ¥${budget.toInt()}/人", style = MaterialTheme.typography.bodySmall)
                Text("范围: ${radius / 1000}km", style = MaterialTheme.typography.bodySmall)
                if (uiState.expandedBudget) {
                    Text(
                        "已放宽预算范围",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            CategoryChips(
                selected = uiState.selectedCategory,
                onSelect = { viewModel.setCategory(it) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                uiState.error != null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(uiState.error ?: "", color = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = {
                                viewModel.search(lat, lng, budget, radius, initialCategory)
                            }) {
                                Text("重试")
                            }
                        }
                    }
                }
                viewModel.filteredRestaurants().isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "附近没找到合适的店",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "试试扩大搜索范围",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(viewModel.filteredRestaurants()) { restaurant ->
                            RestaurantCard(
                                restaurant = restaurant,
                                onClick = { onRestaurantClick(restaurant.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
