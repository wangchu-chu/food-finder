package com.foodfinder.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.foodfinder.app.data.local.dao.SearchCacheDao
import com.foodfinder.app.data.local.entity.CachedRestaurantEntity

@Database(entities = [CachedRestaurantEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun searchCacheDao(): SearchCacheDao

    companion object {
        fun build(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "foodfinder_cache.db"
            ).build()
        }
    }
}
