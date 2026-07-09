package com.foodfinder.app

import android.app.Application
import com.foodfinder.app.data.ServerConfig
import com.foodfinder.app.data.api.ApiClient
import com.foodfinder.app.data.local.AppDatabase

class FoodFinderApp : Application() {
    val database: AppDatabase by lazy {
        AppDatabase.build(this)
    }

    override fun onCreate() {
        super.onCreate()
        ApiClient.init(this)
    }
}
