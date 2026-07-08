package com.foodfinder.data

import com.foodfinder.model.Restaurant
import java.sql.Statement

object RestaurantDao {

    fun insert(restaurant: Restaurant) {
        val sql = """
            INSERT OR REPLACE INTO restaurants (amap_id, name, category, avg_price, rating, lat, lng, address, phone, open_hours)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()
        Database.getConnection().prepareStatement(sql).use { stmt ->
            stmt.setString(1, restaurant.amapId)
            stmt.setString(2, restaurant.name)
            stmt.setString(3, restaurant.category)
            stmt.setObject(4, restaurant.avgPrice)
            stmt.setObject(5, restaurant.rating)
            stmt.setDouble(6, restaurant.lat)
            stmt.setDouble(7, restaurant.lng)
            stmt.setString(8, restaurant.address)
            stmt.setString(9, restaurant.phone)
            stmt.setString(10, restaurant.openHours)
            stmt.executeUpdate()
        }
    }

    fun insertBatch(restaurants: List<Restaurant>) {
        val sql = """
            INSERT OR REPLACE INTO restaurants (amap_id, name, category, avg_price, rating, lat, lng, address, phone, open_hours)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()
        Database.getConnection().prepareStatement(sql).use { stmt ->
            for (r in restaurants) {
                stmt.setString(1, r.amapId)
                stmt.setString(2, r.name)
                stmt.setString(3, r.category)
                stmt.setObject(4, r.avgPrice)
                stmt.setObject(5, r.rating)
                stmt.setDouble(6, r.lat)
                stmt.setDouble(7, r.lng)
                stmt.setString(8, r.address)
                stmt.setString(9, r.phone)
                stmt.setString(10, r.openHours)
                stmt.addBatch()
            }
            stmt.executeBatch()
        }
    }

    fun findByAmapId(amapId: String): Restaurant? {
        val sql = "SELECT * FROM restaurants WHERE amap_id = ?"
        Database.getConnection().prepareStatement(sql).use { stmt ->
            stmt.setString(1, amapId)
            stmt.executeQuery().use { rs ->
                if (rs.next()) {
                    return mapRow(rs)
                }
            }
        }
        return null
    }

    fun search(lat: Double, lng: Double, radiusMeters: Int, category: String?): List<Restaurant> {
        val sql = buildString {
            append("SELECT * FROM restaurants WHERE 1=1 ")
            if (category != null) {
                append("AND category = ? ")
            }
        }
        Database.getConnection().prepareStatement(sql).use { stmt ->
            var paramIndex = 1
            if (category != null) {
                stmt.setString(paramIndex++, category)
            }
            stmt.executeQuery().use { rs ->
                val results = mutableListOf<Restaurant>()
                while (rs.next()) {
                    val restaurant = mapRow(rs)
                    val distance = haversineDistance(lat, lng, restaurant.lat, restaurant.lng)
                    if (distance <= radiusMeters) {
                        results.add(restaurant)
                    }
                }
                return results
            }
        }
    }

    private fun mapRow(rs: java.sql.ResultSet): Restaurant {
        return Restaurant(
            amapId = rs.getString("amap_id"),
            name = rs.getString("name"),
            category = rs.getString("category"),
            avgPrice = rs.getDouble("avg_price").takeIf { !rs.wasNull() },
            rating = rs.getDouble("rating").takeIf { !rs.wasNull() },
            lat = rs.getDouble("lat"),
            lng = rs.getDouble("lng"),
            address = rs.getString("address"),
            phone = rs.getString("phone"),
            openHours = rs.getString("open_hours")
        )
    }

    private fun haversineDistance(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val R = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLng / 2) * Math.sin(dLng / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return R * c
    }
}
