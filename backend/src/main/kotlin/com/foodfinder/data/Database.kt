package com.foodfinder.data

import com.foodfinder.config.AppConfig
import java.sql.Connection
import java.sql.DriverManager

object Database {
    private var connection: Connection? = null

    fun init() {
        Class.forName("org.sqlite.JDBC")
        connection = DriverManager.getConnection("jdbc:sqlite:${AppConfig.DB_PATH}")
        createTables()
    }

    fun getConnection(): Connection {
        return connection ?: throw IllegalStateException("Database not initialized. Call Database.init() first.")
    }

    private fun createTables() {
        val conn = getConnection()
        conn.createStatement().use { stmt ->
            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS restaurants (
                    amap_id TEXT PRIMARY KEY,
                    name TEXT NOT NULL,
                    category TEXT NOT NULL,
                    avg_price REAL,
                    rating REAL,
                    photo_url TEXT,
                    lat REAL NOT NULL,
                    lng REAL NOT NULL,
                    address TEXT NOT NULL,
                    phone TEXT,
                    open_hours TEXT,
                    updated_at TEXT NOT NULL DEFAULT (datetime('now'))
                )
            """.trimIndent())

            // migrate existing tables that lack photo_url
            try {
                stmt.executeUpdate("ALTER TABLE restaurants ADD COLUMN photo_url TEXT")
            } catch (_: Exception) {}

            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS group_deals (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    restaurant_id TEXT NOT NULL,
                    title TEXT NOT NULL,
                    price REAL NOT NULL,
                    original_price REAL,
                    platform TEXT NOT NULL,
                    updated_at TEXT NOT NULL DEFAULT (datetime('now')),
                    FOREIGN KEY (restaurant_id) REFERENCES restaurants(amap_id)
                )
            """.trimIndent())
        }
    }
}
