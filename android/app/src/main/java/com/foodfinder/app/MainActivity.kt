package com.foodfinder.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.foodfinder.app.ui.screen.DetailScreen
import com.foodfinder.app.ui.screen.ResultListScreen
import com.foodfinder.app.ui.screen.SearchScreen
import com.foodfinder.app.ui.theme.FoodFinderTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FoodFinderTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    NavHost(
                        navController = navController,
                        startDestination = "search"
                    ) {
                        composable("search") {
                            SearchScreen(
                                onSearch = { lat, lng, budget, radius, category ->
                                    navController.navigate(
                                        "results/$lat/$lng/$budget/$radius/${category ?: "all"}"
                                    )
                                }
                            )
                        }
                        composable("results/{lat}/{lng}/{budget}/{radius}/{category}") { backStackEntry ->
                            val lat = backStackEntry.arguments?.getString("lat")?.toDoubleOrNull() ?: 0.0
                            val lng = backStackEntry.arguments?.getString("lng")?.toDoubleOrNull() ?: 0.0
                            val budget = backStackEntry.arguments?.getString("budget")?.toDoubleOrNull() ?: 50.0
                            val radius = backStackEntry.arguments?.getString("radius")?.toIntOrNull() ?: 1000
                            val category = backStackEntry.arguments?.getString("category")?.let {
                                if (it == "all") null else it
                            }
                            ResultListScreen(
                                lat = lat,
                                lng = lng,
                                budget = budget,
                                radius = radius,
                                initialCategory = category,
                                onRestaurantClick = { id -> navController.navigate("detail/$id") },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("detail/{id}") { backStackEntry ->
                            val id = backStackEntry.arguments?.getString("id") ?: ""
                            DetailScreen(
                                restaurantId = id,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
