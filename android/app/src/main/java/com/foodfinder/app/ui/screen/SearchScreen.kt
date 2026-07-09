package com.foodfinder.app.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.foodfinder.app.data.ServerConfig
import com.foodfinder.app.data.api.ApiClient
import com.foodfinder.app.ui.component.BudgetInput
import com.foodfinder.app.ui.component.DistanceSelector
import com.foodfinder.app.viewmodel.SearchViewModel

@Composable
fun SearchScreen(
    onSearch: (Double, Double, Double, Int, String?) -> Unit,
    viewModel: SearchViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showSettings by remember { mutableStateOf(false) }
    var serverUrl = remember { mutableStateOf(ServerConfig.getUrl(context)) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.fetchLocation()
        }
    }

    LaunchedEffect(Unit) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            viewModel.fetchLocation()
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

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
                TextButton(onClick = {
                    val hasPermission = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPermission) {
                        viewModel.fetchLocation()
                    } else {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                }) {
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

        uiState.mapUrl?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = "当前位置",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )
        }

        BudgetInput(
            value = uiState.budget,
            onValueChange = { viewModel.setBudget(it) }
        )

        DistanceSelector(
            valueKm = uiState.radiusKm,
            onValueChange = { viewModel.setRadius(it) }
        )

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    val state = uiState
                    if (viewModel.canSearch()) {
                        val radiusMeters = ((uiState.radiusKm.toDoubleOrNull() ?: 3.0) * 1000).toInt()
                        onSearch(
                            state.currentLat!!, state.currentLng!!,
                            state.budget.toDouble(), radiusMeters, state.category
                        )
                    }
                },
                modifier = Modifier.weight(1f).height(56.dp),
                enabled = viewModel.canSearch()
            ) {
                Text("找吃的", fontSize = 18.sp)
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(onClick = { showSettings = true }) {
                Icon(Icons.Default.Settings, contentDescription = "设置")
            }
        }

        if (showSettings) {
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("服务器地址") },
                text = {
                    OutlinedTextField(
                        value = serverUrl.value,
                        onValueChange = { serverUrl.value = it },
                        label = { Text("API URL") },
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        ServerConfig.setUrl(context, serverUrl.value)
                        ApiClient.init(context)
                        showSettings = false
                    }) { Text("保存") }
                },
                dismissButton = {
                    TextButton(onClick = { showSettings = false }) { Text("取消") }
                }
            )
        }
    }
}
