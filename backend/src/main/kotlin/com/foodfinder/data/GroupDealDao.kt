package com.foodfinder.data

import com.foodfinder.model.GroupDeal

object GroupDealDao {

    fun insert(deal: GroupDeal, restaurantId: String) {
        val sql = """
            INSERT INTO group_deals (restaurant_id, title, price, original_price, platform)
            VALUES (?, ?, ?, ?, ?)
        """.trimIndent()
        Database.getConnection().prepareStatement(sql).use { stmt ->
            stmt.setString(1, restaurantId)
            stmt.setString(2, deal.title)
            stmt.setDouble(3, deal.price)
            stmt.setObject(4, deal.originalPrice)
            stmt.setString(5, deal.platform)
            stmt.executeUpdate()
        }
    }

    fun findByRestaurantId(restaurantId: String): List<GroupDeal> {
        val sql = "SELECT * FROM group_deals WHERE restaurant_id = ?"
        Database.getConnection().prepareStatement(sql).use { stmt ->
            stmt.setString(1, restaurantId)
            stmt.executeQuery().use { rs ->
                val deals = mutableListOf<GroupDeal>()
                while (rs.next()) {
                    deals.add(
                        GroupDeal(
                            title = rs.getString("title"),
                            price = rs.getDouble("price"),
                            originalPrice = rs.getDouble("original_price").takeIf { !rs.wasNull() },
                            platform = rs.getString("platform")
                        )
                    )
                }
                return deals
            }
        }
    }

    fun clearAll() {
        Database.getConnection().createStatement().use { stmt ->
            stmt.executeUpdate("DELETE FROM group_deals")
        }
    }
}
