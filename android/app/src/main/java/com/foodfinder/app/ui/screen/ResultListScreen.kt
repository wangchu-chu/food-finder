package com.foodfinder.app.ui.screen

import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.foodfinder.app.data.api.dto.RestaurantResultDto
import com.foodfinder.app.ui.component.RestaurantCard
import com.foodfinder.app.viewmodel.ResultListViewModel
import kotlinx.coroutines.delay
import kotlin.random.Random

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
                    TextButton(onClick = onBack) { Text("返回") }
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
                Text("范围: ${"%.1f".format(radius / 1000.0)}km", style = MaterialTheme.typography.bodySmall)
                if (uiState.expandedBudget) {
                    Text("已放宽预算范围", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            when {
                uiState.isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                uiState.error != null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(uiState.error ?: "", color = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = { viewModel.search(lat, lng, budget, radius, initialCategory) }) {
                                Text("重试")
                            }
                        }
                    }
                }
                viewModel.filteredRestaurants().isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("附近没找到合适的店", style = MaterialTheme.typography.titleMedium)
                    }
                }
                else -> {
                    val restaurants = viewModel.filteredRestaurants()
                    var showPicker by remember { mutableStateOf(false) }

                    Box(Modifier.weight(1f)) {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(restaurants) { restaurant ->
                                RestaurantCard(
                                    restaurant = restaurant,
                                    onClick = { onRestaurantClick(restaurant.id) }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { showPicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary
                        )
                    ) {
                        Text("随机选一个", fontSize = 16.sp)
                    }

                    if (showPicker) {
                        RandomPickerDialog(
                            restaurants = restaurants,
                            onPick = { picked ->
                                showPicker = false
                                onRestaurantClick(picked.id)
                            },
                            onDismiss = { showPicker = false }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RandomPickerDialog(
    restaurants: List<RestaurantResultDto>,
    onPick: (RestaurantResultDto) -> Unit,
    onDismiss: () -> Unit
) {
    var currentIndex by remember { mutableStateOf(0) }
    var isSpinning by remember { mutableStateOf(true) }
    var pickedRestaurant by remember { mutableStateOf<RestaurantResultDto?>(null) }
    var spinKey by remember { mutableStateOf(0) }

    LaunchedEffect(spinKey) {
        isSpinning = true
        pickedRestaurant = null
        val totalSteps = restaurants.size + Random.nextInt(restaurants.size).coerceAtLeast(5)
        for (i in 0 until totalSteps) {
            currentIndex = i % restaurants.size
            val progress = i.toFloat() / totalSteps
            val delayMs = (15 + progress * progress * 80).toLong()
            delay(delayMs)
        }
        pickedRestaurant = restaurants[currentIndex]
        isSpinning = false
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "帮你选一个",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(24.dp))

            if (isSpinning) {
                val r = restaurants[currentIndex]
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        r.photoUrl?.let {
                            AsyncImage(
                                model = it, contentDescription = r.name,
                                modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(r.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(r.address, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            r.avgPrice?.let { Text("人均 ¥${it.toInt()}", style = MaterialTheme.typography.bodyMedium) }
                            Text("${"%.1f".format(r.distance / 1000.0)}km", style = MaterialTheme.typography.bodyMedium)
                            r.rating?.let { Text("★ $it", style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            } else {
                pickedRestaurant?.let { r ->
                    Text("就这家吧！", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(16.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            r.photoUrl?.let {
                                AsyncImage(
                                    model = it, contentDescription = r.name,
                                    modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(r.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text(r.address, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                r.avgPrice?.let { Text("人均 ¥${it.toInt()}", style = MaterialTheme.typography.bodyMedium) }
                                Text("${"%.1f".format(r.distance / 1000.0)}km", style = MaterialTheme.typography.bodyMedium)
                                r.rating?.let { Text("★ $it", style = MaterialTheme.typography.bodyMedium) }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            if (!isSpinning) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = {
                        pickedRestaurant?.let { onPick(it) }
                    }) { Text("就这家", fontSize = 16.sp) }
                    OutlinedButton(onClick = {
                        spinKey++
                    }) { Text("换一个", fontSize = 16.sp) }
                }
            } else {
                Text("正在选择中...", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(16.dp))
            if (!isSpinning) {
                TextButton(onClick = onDismiss) { Text("返回列表") }
            }
        }
    }
}
