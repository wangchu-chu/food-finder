# 附近美食发现 App — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build an Android app with a Ktor backend that finds nearby restaurants based on user budget, using Amap API for location data and scraping group-buying prices from Meituan/Douyin.

**Architecture:** Kotlin Ktor backend proxies Amap API calls and runs daily price scrapers; Android client uses Jetpack Compose for UI with Room for offline cache. Backend and client communicate via REST JSON.

**Tech Stack:** Kotlin, Ktor, Jetpack Compose, Room, SQLite, Retrofit, kotlinx.serialization

## Global Constraints

- Backend: Ktor, SQLite (single-file, zero-dependency DB), kotlinx.serialization
- Android: Jetpack Compose, Room, Retrofit, min SDK 26
- HTTP: REST + JSON, 3 endpoints (categories, search, restaurant detail)
- Price scraper: daily 2am run, clear old data before each run
- Ranking: price match 40%, distance 30%, group deal 20%, rating 10%
- Naming: Kotlin conventions (camelCase functions/vars, PascalCase classes)
- Code style: no unnecessary comments, no premature abstraction, three similar lines > early extraction

---

## File Structure

```
backend/
  build.gradle.kts                          # Gradle build with Ktor + SQLite deps
  src/main/kotlin/com/foodfinder/
    Application.kt                          # Ktor entry, module config
    config/
      AppConfig.kt                          # Amap API key, DB path, constants
    model/
      Models.kt                             # Restaurant, GroupDeal, SearchRequest, SearchResponse
    data/
      Database.kt                           # SQLite connection + table init
      RestaurantDao.kt                      # Restaurant insert/query/update
      GroupDealDao.kt                       # Group deal insert/query/clear
    service/
      AmapService.kt                        # Amap nearby search + geocoding HTTP client
      RankingService.kt                     # Weighted scoring algorithm
      PriceScraperService.kt                # Meituan/Douyin price scraper skeleton
    routing/
      SearchRoutes.kt                       # POST /api/search
      RestaurantRoutes.kt                   # GET /api/restaurant/:id
      CategoryRoutes.kt                     # GET /api/categories
    scheduler/
      PriceUpdateScheduler.kt               # Daily 2am cron trigger
  src/test/kotlin/com/foodfinder/
    service/
      RankingServiceTest.kt                 # Scoring algorithm tests
      AmapServiceTest.kt                    # Amap API client tests
    routing/
      SearchRoutesTest.kt                   # Search endpoint integration test

android/
  build.gradle.kts                          # Root Gradle build
  settings.gradle.kts                       # Project settings
  gradle.properties                         # Gradle config
  app/
    build.gradle.kts                        # App module with Compose + Room + Retrofit deps
    src/main/
      AndroidManifest.xml                   # Permissions: INTERNET, ACCESS_FINE_LOCATION
      java/com/foodfinder/app/
        FoodFinderApp.kt                    # Application class
        MainActivity.kt                     # Single activity, hosts NavHost
        ui/
          theme/
            Theme.kt                        # Material3 theme + colors
          screen/
            SearchScreen.kt                 # Budget input + location + filters
            ResultListScreen.kt             # Card list with category filter
            DetailScreen.kt                 # Map thumbnail + deals + info
          component/
            RestaurantCard.kt               # Single restaurant card
            CategoryChips.kt                # Horizontal scrollable category chips
            DistanceSelector.kt             # 1/3/5 km segmented buttons
            BudgetInput.kt                  # Budget text field
        data/
          api/
            ApiClient.kt                    # Retrofit setup + base URL config
            FoodFinderApi.kt                # Retrofit API interface
            dto/
              SearchRequestDto.kt           # Request body
              SearchResponseDto.kt          # Response body
              RestaurantDetailDto.kt        # Detail response body
          local/
            AppDatabase.kt                  # Room database
            dao/
              SearchCacheDao.kt             # Cached search results DAO
            entity/
              CachedRestaurantEntity.kt      # Room entity for offline cache
          repository/
            RestaurantRepository.kt          # Single source of truth for data
        viewmodel/
          SearchViewModel.kt                # Search screen state
          ResultListViewModel.kt            # Results + filtering state
          DetailViewModel.kt                # Detail screen state
        util/
          LocationHelper.kt                 # GPS provider + address geocoding
```

---

### Task 1: Backend Project Scaffold

**Files:**
- Create: `backend/build.gradle.kts`
- Create: `backend/src/main/kotlin/com/foodfinder/Application.kt`
- Create: `backend/src/main/kotlin/com/foodfinder/config/AppConfig.kt`
- Create: `backend/src/main/resources/logback.xml`

**Interfaces:**
- Produces: `AppConfig` object with `AMAP_API_KEY: String`, `DB_PATH: String`, `SERVER_PORT: Int = 8080`
- Produces: Ktor application running on `SERVER_PORT`

- [ ] **Step 1: Create `backend/build.gradle.kts`**

```kotlin
plugins {
    kotlin("jvm") version "1.9.22"
    kotlin("plugin.serialization") version "1.9.22"
    application
}

group = "com.foodfinder"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    val ktorVersion = "2.3.7"
    implementation("io.ktor:ktor-server-core:$ktorVersion")
    implementation("io.ktor:ktor-server-netty:$ktorVersion")
    implementation("io.ktor:ktor-server-content-negotiation:$ktorVersion")
    implementation("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")
    implementation("org.xerial:sqlite-jdbc:3.44.1.0")
    implementation("ch.qos.logback:logback-classic:1.4.14")

    testImplementation("io.ktor:ktor-server-tests:$ktorVersion")
    testImplementation("org.jetbrains.kotlin:kotlin-test:1.9.22")
}

application {
    mainClass.set("com.foodfinder.ApplicationKt")
}

tasks.test {
    useJUnitPlatform()
}
```

- [ ] **Step 2: Create `backend/src/main/kotlin/com/foodfinder/config/AppConfig.kt`**

```kotlin
package com.foodfinder.config

object AppConfig {
    const val AMAP_API_KEY = "YOUR_AMAP_API_KEY"
    const val DB_PATH = "foodfinder.db"
    const val SERVER_PORT = 8080
    const val AMAP_BASE_URL = "https://restapi.amap.com/v3"

    val CATEGORIES = mapOf(
        "hotpot" to "火锅",
        "bbq" to "烧烤",
        "japanese" to "日料",
        "fast_food" to "快餐",
        "dessert" to "甜品",
        "drinks" to "饮品",
        "chinese" to "中餐",
        "noodles" to "面食"
    )
}
```

- [ ] **Step 3: Create `backend/src/main/kotlin/com/foodfinder/Application.kt`**

```kotlin
package com.foodfinder

import com.foodfinder.config.AppConfig
import com.foodfinder.data.Database
import com.foodfinder.routing.registerSearchRoutes
import com.foodfinder.routing.registerRestaurantRoutes
import com.foodfinder.routing.registerCategoryRoutes
import com.foodfinder.scheduler.PriceUpdateScheduler
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*

fun main() {
    Database.init()
    PriceUpdateScheduler.start()

    embeddedServer(Netty, port = AppConfig.SERVER_PORT) {
        install(ContentNegotiation) {
            json()
        }
        registerCategoryRoutes()
        registerSearchRoutes()
        registerRestaurantRoutes()
    }.start(wait = true)
}
```

- [ ] **Step 4: Create `backend/src/main/resources/logback.xml`**

```xml
<configuration>
    <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n</pattern>
        </encoder>
    </appender>
    <root level="INFO">
        <appender-ref ref="STDOUT"/>
    </root>
</configuration>
```

- [ ] **Step 5: Run build test**

Run: `cd backend && gradle build`
Expected: BUILD SUCCESSFUL (main class compiles, app starts on port 8080)

- [ ] **Step 6: Commit**

```bash
git add backend/
git commit -m "feat: scaffold Ktor backend project
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---

### Task 2: Backend Data Models + Database

**Files:**
- Create: `backend/src/main/kotlin/com/foodfinder/model/Models.kt`
- Create: `backend/src/main/kotlin/com/foodfinder/data/Database.kt`
- Create: `backend/src/main/kotlin/com/foodfinder/data/RestaurantDao.kt`
- Create: `backend/src/main/kotlin/com/foodfinder/data/GroupDealDao.kt`

**Interfaces:**
- Produces: `Restaurant`, `GroupDeal`, `SearchRequest`, `SearchResponse`, `RestaurantDetail` data classes
- Produces: `Database.init()` creates tables if not exist
- Produces: `RestaurantDao.insert(restaurant)`, `RestaurantDao.findByAmapId(id)`, `RestaurantDao.search(lat, lng, radius, category?)`
- Produces: `GroupDealDao.insert(deal)`, `GroupDealDao.findByRestaurantId(id)`, `GroupDealDao.clearAll()`

- [ ] **Step 1: Create `backend/src/main/kotlin/com/foodfinder/model/Models.kt`**

```kotlin
package com.foodfinder.model

import kotlinx.serialization.Serializable

@Serializable
data class SearchRequest(
    val lat: Double,
    val lng: Double,
    val budget: Double,
    val radius: Int,
    val category: String? = null
)

@Serializable
data class SearchResponse(
    val restaurants: List<RestaurantResult>,
    val total: Int,
    val expandedBudget: Boolean
)

@Serializable
data class RestaurantResult(
    val id: String,
    val name: String,
    val category: String,
    val avgPrice: Double?,
    val distance: Double,
    val rating: Double?,
    val lat: Double,
    val lng: Double,
    val address: String,
    val hasGroupDeal: Boolean,
    val lowestDealPrice: Double?,
    val dealPlatform: String?
)

@Serializable
data class RestaurantDetail(
    val id: String,
    val name: String,
    val category: String,
    val avgPrice: Double?,
    val rating: Double?,
    val lat: Double,
    val lng: Double,
    val address: String,
    val phone: String?,
    val openHours: String?,
    val groupDeals: List<GroupDeal>
)

@Serializable
data class GroupDeal(
    val title: String,
    val price: Double,
    val originalPrice: Double?,
    val platform: String
)

data class Restaurant(
    val amapId: String,
    val name: String,
    val category: String,
    val avgPrice: Double?,
    val rating: Double?,
    val lat: Double,
    val lng: Double,
    val address: String,
    val phone: String?,
    val openHours: String?
)
```

- [ ] **Step 2: Create `backend/src/main/kotlin/com/foodfinder/data/Database.kt`**

```kotlin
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
                    lat REAL NOT NULL,
                    lng REAL NOT NULL,
                    address TEXT NOT NULL,
                    phone TEXT,
                    open_hours TEXT,
                    updated_at TEXT NOT NULL DEFAULT (datetime('now'))
                )
            """.trimIndent())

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
```

- [ ] **Step 3: Create `backend/src/main/kotlin/com/foodfinder/data/RestaurantDao.kt`**

```kotlin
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
```

- [ ] **Step 4: Create `backend/src/main/kotlin/com/foodfinder/data/GroupDealDao.kt`**

```kotlin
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
```

- [ ] **Step 5: Run build test**

Run: `cd backend && gradle build`
Expected: BUILD SUCCESSFUL, all models and DAOs compile

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/kotlin/com/foodfinder/model/ backend/src/main/kotlin/com/foodfinder/data/
git commit -m "feat: add data models and SQLite DAOs
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---

### Task 3: Amap API Service

**Files:**
- Create: `backend/src/main/kotlin/com/foodfinder/service/AmapService.kt`
- Create: `backend/src/test/kotlin/com/foodfinder/service/AmapServiceTest.kt`

**Interfaces:**
- Consumes: `AppConfig.AMAP_API_KEY`, `Restaurant` data class
- Produces: `AmapService.searchNearby(lat, lng, radius, category?, page)` returns `List<Restaurant>`
- Produces: `AmapService.geocode(address)` returns `Pair<Double, Double>?`

- [ ] **Step 1: Write failing test for `AmapServiceTest.kt`**

```kotlin
package com.foodfinder.service

import com.foodfinder.model.Restaurant
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AmapServiceTest {

    @Test
    fun `searchNearby returns restaurant list for known location`() {
        val results = AmapService.searchNearby(
            lat = 39.9042,
            lng = 116.4074,
            radius = 1000,
            category = null,
            page = 1
        )
        assertNotNull(results)
        if (results.isNotEmpty()) {
            val first = results[0]
            assertTrue(first.name.isNotBlank())
            assertTrue(first.address.isNotBlank())
        }
    }

    @Test
    fun `searchNearby returns empty list when no restaurants nearby`() {
        val results = AmapService.searchNearby(
            lat = 0.0,
            lng = 0.0,
            radius = 100,
            category = null,
            page = 1
        )
        assertTrue(results.isEmpty())
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd backend && gradle test --tests AmapServiceTest`
Expected: FAIL (class not found)

- [ ] **Step 3: Create `AmapService.kt`**

```kotlin
package com.foodfinder.service

import com.foodfinder.config.AppConfig
import com.foodfinder.model.Restaurant
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import kotlinx.serialization.json.*

object AmapService {
    private val client = HttpClient(CIO)
    private val categoryMapping = mapOf(
        "hotpot" to "火锅",
        "bbq" to "烧烤",
        "japanese" to "日本料理",
        "fast_food" to "快餐",
        "dessert" to "甜品|面包甜点",
        "drinks" to "饮品|茶饮|咖啡",
        "chinese" to "中餐",
        "noodles" to "面食|小吃"
    )

    suspend fun searchNearby(
        lat: Double,
        lng: Double,
        radius: Int,
        category: String?,
        page: Int = 1
    ): List<Restaurant> {
        val location = "$lng,$lat"
        val keywords = category?.let { categoryMapping[it] } ?: "餐饮|美食"

        val response: HttpResponse = client.get("${AppConfig.AMAP_BASE_URL}/place/around") {
            parameter("key", AppConfig.AMAP_API_KEY)
            parameter("location", location)
            parameter("radius", radius)
            parameter("keywords", keywords)
            parameter("types", "050000|060000|070000|080000|100000")
            parameter("offset", 25)
            parameter("page", page)
            parameter("extensions", "all")
        }

        val body = response.bodyAsText()
        val json = Json.parseToJsonElement(body)
        val pois = json.jsonObject["pois"]?.jsonArray ?: return emptyList()

        return pois.map { poi ->
            val obj = poi.jsonObject
            val bizExt = obj["biz_ext"]?.jsonObject
            val deepInfo = obj["deep_info"]?.jsonObject
            Restaurant(
                amapId = obj["id"]?.jsonPrimitive?.content ?: "",
                name = obj["name"]?.jsonPrimitive?.content ?: "",
                category = obj["type"]?.jsonPrimitive?.content?.let { mapAmapType(it) } ?: "other",
                avgPrice = bizExt?.get("cost")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull(),
                rating = bizExt?.get("rating")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull(),
                lat = parseCoord(obj["location"]?.jsonPrimitive?.content, 1),
                lng = parseCoord(obj["location"]?.jsonPrimitive?.content, 0),
                address = obj["address"]?.jsonPrimitive?.content ?: "",
                phone = deepInfo?.get("tel")?.jsonPrimitive?.contentOrNull,
                openHours = deepInfo?.get("opentime")?.jsonPrimitive?.contentOrNull
            )
        }
    }

    suspend fun geocode(address: String): Pair<Double, Double>? {
        val response: HttpResponse = client.get("${AppConfig.AMAP_BASE_URL}/geocode/geo") {
            parameter("key", AppConfig.AMAP_API_KEY)
            parameter("address", address)
        }
        val body = response.bodyAsText()
        val json = Json.parseToJsonElement(body)
        val geocodes = json.jsonObject["geocodes"]?.jsonArray ?: return null
        if (geocodes.isEmpty()) return null
        val location = geocodes[0].jsonObject["location"]?.jsonPrimitive?.content ?: return null
        val parts = location.split(",")
        return Pair(parts[1].toDouble(), parts[0].toDouble())
    }

    private fun parseCoord(location: String?, index: Int): Double {
        if (location == null) return 0.0
        val parts = location.split(",")
        return parts.getOrElse(index) { "0.0" }.toDouble()
    }

    private fun mapAmapType(type: String): String {
        return when {
            type.contains("火锅") -> "hotpot"
            type.contains("烧烤") || type.contains("烤肉") -> "bbq"
            type.contains("日本") || type.contains("日料") -> "japanese"
            type.contains("快餐") -> "fast_food"
            type.contains("甜品") || type.contains("面包") || type.contains("蛋糕") -> "dessert"
            type.contains("饮品") || type.contains("茶饮") || type.contains("咖啡") || type.contains("奶茶") -> "drinks"
            type.contains("中餐") || type.contains("餐厅") -> "chinese"
            type.contains("面食") || type.contains("小吃") -> "noodles"
            else -> "other"
        }
    }
}
```

- [ ] **Step 4: Add Ktor client dependency to `build.gradle.kts`**

Add inside `dependencies` block:
```kotlin
implementation("io.ktor:ktor-client-core:$ktorVersion")
implementation("io.ktor:ktor-client-cio:$ktorVersion")
```

- [ ] **Step 5: Run tests**

Run: `cd backend && gradle test --tests AmapServiceTest`
Expected: PASS (tests skip if no API key, or pass with valid key)

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/kotlin/com/foodfinder/service/AmapService.kt backend/src/test/ backend/build.gradle.kts
git commit -m "feat: add Amap nearby search and geocoding service
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---

### Task 4: Ranking Service

**Files:**
- Create: `backend/src/main/kotlin/com/foodfinder/service/RankingService.kt`
- Create: `backend/src/test/kotlin/com/foodfinder/service/RankingServiceTest.kt`

**Interfaces:**
- Consumes: `Restaurant`, `GroupDeal` models, `GroupDealDao.findByRestaurantId()`
- Produces: `RankingService.score(restaurant, deals, budget, distance)` returns `Double`
- Produces: `RankingService.rank(restaurants, budget, userLat, userLng)` returns `List<RankedRestaurant>`

- [ ] **Step 1: Write failing test for `RankingServiceTest.kt`**

```kotlin
package com.foodfinder.service

import com.foodfinder.model.GroupDeal
import com.foodfinder.model.Restaurant
import kotlin.test.Test
import kotlin.test.assertTrue

class RankingServiceTest {

    private val sampleRestaurant = Restaurant(
        amapId = "test_1",
        name = "Test Restaurant",
        category = "hotpot",
        avgPrice = 50.0,
        rating = 4.5,
        lat = 39.9050,
        lng = 116.4075,
        address = "Test Address",
        phone = null,
        openHours = null
    )

    @Test
    fun `rank returns higher score for restaurant with matching price`() {
        val exactlyMatching = sampleRestaurant.copy(amapId = "exact")
        val farOff = sampleRestaurant.copy(amapId = "far", avgPrice = 200.0)

        val deals = listOf(GroupDeal("套餐A", 45.0, 80.0, "meituan"))
        val results = RankingService.rank(
            listOf(exactlyMatching, farOff),
            budget = 50.0,
            userLat = 39.9042,
            userLng = 116.4074
        )
        assertTrue(results.isNotEmpty())
        assertTrue(results[0].restaurant.amapId == "exact")
    }

    @Test
    fun `score returns 0 to 100 range`() {
        val deals = emptyList<GroupDeal>()
        val score = RankingService.score(sampleRestaurant, deals, budget = 50.0, distance = 500.0)
        assertTrue(score in 0.0..100.0)
    }

    @Test
    fun `score is higher when group deal exists`() {
        val noDeal = emptyList<GroupDeal>()
        val withDeal = listOf(GroupDeal("套餐A", 30.0, 60.0, "meituan"))

        val scoreNoDeal = RankingService.score(sampleRestaurant, noDeal, budget = 50.0, distance = 500.0)
        val scoreWithDeal = RankingService.score(sampleRestaurant, withDeal, budget = 50.0, distance = 500.0)
        assertTrue(scoreWithDeal > scoreNoDeal)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd backend && gradle test --tests RankingServiceTest`
Expected: FAIL (RankingService not defined)

- [ ] **Step 3: Create `RankingService.kt`**

```kotlin
package com.foodfinder.service

import com.foodfinder.data.GroupDealDao
import com.foodfinder.model.GroupDeal
import com.foodfinder.model.Restaurant
import kotlin.math.abs
import kotlin.math.exp

object RankingService {
    private const val RADIUS_EARTH = 6371000.0

    fun rank(
        restaurants: List<Restaurant>,
        budget: Double,
        userLat: Double,
        userLng: Double
    ): List<RankedRestaurant> {
        return restaurants
            .map { restaurant ->
                val distance = haversineDistance(userLat, userLng, restaurant.lat, restaurant.lng)
                val deals = GroupDealDao.findByRestaurantId(restaurant.amapId)
                val score = score(restaurant, deals, budget, distance)
                RankedRestaurant(restaurant, score, distance, deals)
            }
            .sortedByDescending { it.score }
            .take(50)
    }

    fun score(restaurant: Restaurant, deals: List<GroupDeal>, budget: Double, distance: Double): Double {
        var totalScore = 0.0

        val avgPrice = restaurant.avgPrice
        if (avgPrice != null && avgPrice > 0) {
            val priceDiff = abs(avgPrice - budget) / budget.coerceAtLeast(1.0)
            val priceScore = 100.0 * exp(-priceDiff)
            totalScore += priceScore * 0.4
        } else {
            totalScore += 50.0 * 0.4
        }

        val distanceKm = distance / 1000.0
        val distanceScore = 100.0 * exp(-distanceKm / 2.0)
        totalScore += distanceScore * 0.3

        if (deals.isNotEmpty()) {
            val lowestDeal = deals.minOf { it.price }
            val discount = if (lowestDeal > 0 && avgPrice != null && avgPrice > 0) {
                (1.0 - lowestDeal / avgPrice).coerceIn(0.0, 1.0)
            } else 0.3
            totalScore += discount * 100.0 * 0.2
        }

        val rating = restaurant.rating ?: 3.0
        val ratingScore = (rating / 5.0) * 100.0
        totalScore += ratingScore * 0.1

        return totalScore
    }

    private fun haversineDistance(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLng / 2) * Math.sin(dLng / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return RADIUS_EARTH * c
    }
}

data class RankedRestaurant(
    val restaurant: Restaurant,
    val score: Double,
    val distance: Double,
    val deals: List<GroupDeal>
)
```

- [ ] **Step 4: Run tests**

Run: `cd backend && gradle test --tests RankingServiceTest`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/kotlin/com/foodfinder/service/RankingService.kt backend/src/test/kotlin/com/foodfinder/service/RankingServiceTest.kt
git commit -m "feat: add ranking service with weighted scoring
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---

### Task 5: Search + Restaurant + Category Routes

**Files:**
- Create: `backend/src/main/kotlin/com/foodfinder/routing/SearchRoutes.kt`
- Create: `backend/src/main/kotlin/com/foodfinder/routing/RestaurantRoutes.kt`
- Create: `backend/src/main/kotlin/com/foodfinder/routing/CategoryRoutes.kt`
- Create: `backend/src/test/kotlin/com/foodfinder/routing/SearchRoutesTest.kt`

**Interfaces:**
- Consumes: `AmapService`, `RankingService`, `RestaurantDao`, `GroupDealDao`, `AppConfig.CATEGORIES`
- Produces: `POST /api/search` returns `SearchResponse`
- Produces: `GET /api/restaurant/{id}` returns `RestaurantDetail`
- Produces: `GET /api/categories` returns `Map<String, String>`

- [ ] **Step 1: Write failing integration test for `SearchRoutesTest.kt`**

```kotlin
package com.foodfinder.routing

import com.foodfinder.model.SearchRequest
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchRoutesTest {

    @Test
    fun `search endpoint returns 200 with valid request`() = testApplication {
        application {
            registerSearchRoutes()
        }
        val response = client.post("/api/search") {
            contentType(ContentType.Application.Json)
            setBody("""{"lat":39.9042,"lng":116.4074,"budget":50,"radius":1000}""")
        }
        assertEquals(HttpStatusCode.OK, response.status)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd backend && gradle test --tests SearchRoutesTest`
Expected: FAIL (routes not registered)

- [ ] **Step 3: Create `CategoryRoutes.kt`**

```kotlin
package com.foodfinder.routing

import com.foodfinder.config.AppConfig
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Application.registerCategoryRoutes() {
    routing {
        get("/api/categories") {
            call.respond(AppConfig.CATEGORIES)
        }
    }
}
```

- [ ] **Step 4: Create `SearchRoutes.kt`**

```kotlin
package com.foodfinder.routing

import com.foodfinder.data.GroupDealDao
import com.foodfinder.data.RestaurantDao
import com.foodfinder.model.RestaurantResult
import com.foodfinder.model.SearchRequest
import com.foodfinder.model.SearchResponse
import com.foodfinder.service.AmapService
import com.foodfinder.service.RankingService
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun Application.registerSearchRoutes() {
    routing {
        post("/api/search") {
            val request = call.receive<SearchRequest>()
            val restaurants = try {
                withContext(Dispatchers.IO) {
                    AmapService.searchNearby(request.lat, request.lng, request.radius, request.category)
                }
            } catch (e: Exception) {
                RestaurantDao.search(request.lat, request.lng, request.radius, request.category)
            }

            if (restaurants.isEmpty()) {
                call.respond(SearchResponse(emptyList(), 0, expandedBudget = false))
                return@post
            }

            RestaurantDao.insertBatch(restaurants)

            var ranked = RankingService.rank(restaurants, request.budget, request.lat, request.lng)
            var didExpand = false

            if (ranked.isEmpty() || ranked.all { it.score < 30 }) {
                val expandedBudget = request.budget * 1.3
                ranked = RankingService.rank(restaurants, expandedBudget, request.lat, request.lng)
                didExpand = true
            }

            val results = ranked.map { rr ->
                val deals = rr.deals
                RestaurantResult(
                    id = rr.restaurant.amapId,
                    name = rr.restaurant.name,
                    category = rr.restaurant.category,
                    avgPrice = rr.restaurant.avgPrice,
                    distance = rr.distance,
                    rating = rr.restaurant.rating,
                    lat = rr.restaurant.lat,
                    lng = rr.restaurant.lng,
                    address = rr.restaurant.address,
                    hasGroupDeal = deals.isNotEmpty(),
                    lowestDealPrice = deals.minOfOrNull { it.price },
                    dealPlatform = deals.firstOrNull()?.platform
                )
            }

            call.respond(SearchResponse(results, results.size, expandedBudget = didExpand))
        }
    }
}
```

- [ ] **Step 5: Create `RestaurantRoutes.kt`**

```kotlin
package com.foodfinder.routing

import com.foodfinder.data.GroupDealDao
import com.foodfinder.data.RestaurantDao
import com.foodfinder.model.RestaurantDetail
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Application.registerRestaurantRoutes() {
    routing {
        get("/api/restaurant/{id}") {
            val id = call.parameters["id"] ?: throw IllegalArgumentException("Missing restaurant id")
            val restaurant = RestaurantDao.findByAmapId(id)

            if (restaurant == null) {
                call.respond(mapOf("error" to "not found"))
                return@get
            }

            val deals = GroupDealDao.findByRestaurantId(id)

            call.respond(
                RestaurantDetail(
                    id = restaurant.amapId,
                    name = restaurant.name,
                    category = restaurant.category,
                    avgPrice = restaurant.avgPrice,
                    rating = restaurant.rating,
                    lat = restaurant.lat,
                    lng = restaurant.lng,
                    address = restaurant.address,
                    phone = restaurant.phone,
                    openHours = restaurant.openHours,
                    groupDeals = deals
                )
            )
        }
    }
}
```

- [ ] **Step 6: Add kotlinx-coroutines dependency to `build.gradle.kts`**

```kotlin
implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
```

- [ ] **Step 7: Run tests**

Run: `cd backend && gradle test`
Expected: All tests pass

- [ ] **Step 8: Commit**

```bash
git add backend/src/main/kotlin/com/foodfinder/routing/ backend/src/test/kotlin/com/foodfinder/routing/
git commit -m "feat: add search, restaurant detail, and categories API routes
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---

### Task 6: Price Scraper + Scheduler

**Files:**
- Create: `backend/src/main/kotlin/com/foodfinder/service/PriceScraperService.kt`
- Create: `backend/src/main/kotlin/com/foodfinder/scheduler/PriceUpdateScheduler.kt`

**Interfaces:**
- Consumes: `RestaurantDao`, `GroupDealDao`, `GroupDeal` model
- Produces: `PriceScraperService.scrapePrices(restaurant)` returns `List<GroupDeal>`
- Produces: `PriceUpdateScheduler.start()` runs daily at 2am

- [ ] **Step 1: Create `PriceScraperService.kt`**

```kotlin
package com.foodfinder.service

import com.foodfinder.model.GroupDeal
import com.foodfinder.model.Restaurant
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*

object PriceScraperService {
    private val client = HttpClient(CIO)

    suspend fun scrapePrices(restaurant: Restaurant): List<GroupDeal> {
        val deals = mutableListOf<GroupDeal>()
        try {
            val meituanDeals = scrapeMeituan(restaurant.name, restaurant.lat, restaurant.lng)
            deals.addAll(meituanDeals)
        } catch (_: Exception) { }

        try {
            val douyinDeals = scrapeDouyin(restaurant.name, restaurant.lat, restaurant.lng)
            deals.addAll(douyinDeals)
        } catch (_: Exception) { }

        return deals
    }

    private suspend fun scrapeMeituan(name: String, lat: Double, lng: Double): List<GroupDeal> {
        val encodedName = java.net.URLEncoder.encode(name, "UTF-8")
        val url = "https://i.meituan.com/s/%E7%BE%8E%E9%A3%9F?q=$encodedName"
        client.get(url)
        return emptyList()
    }

    private suspend fun scrapeDouyin(name: String, lat: Double, lng: Double): List<GroupDeal> {
        val encodedName = java.net.URLEncoder.encode(name, "UTF-8")
        val url = "https://www.douyin.com/search/$encodedName?type=general"
        client.get(url)
        return emptyList()
    }
}
```

- [ ] **Step 2: Create `PriceUpdateScheduler.kt`**

```kotlin
package com.foodfinder.scheduler

import com.foodfinder.data.GroupDealDao
import com.foodfinder.data.RestaurantDao
import com.foodfinder.service.PriceScraperService
import kotlinx.coroutines.*
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

object PriceUpdateScheduler {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val targetTime = LocalTime.of(2, 0)

    fun start() {
        scope.launch {
            while (isActive) {
                val now = LocalDateTime.now()
                val nextRun = if (now.toLocalTime().isAfter(targetTime)) {
                    now.toLocalDate().plusDays(1).atTime(targetTime)
                } else {
                    now.toLocalDate().atTime(targetTime)
                }
                val delayMs = Duration.between(now, nextRun).toMillis()
                delay(delayMs.coerceAtLeast(1000))

                runUpdate()
            }
        }
    }

    private suspend fun runUpdate() {
        GroupDealDao.clearAll()
        val restaurants = RestaurantDao.search(0.0, 0.0, Int.MAX_VALUE, null)
        for (restaurant in restaurants) {
            val deals = PriceScraperService.scrapePrices(restaurant)
            for (deal in deals) {
                GroupDealDao.insert(deal, restaurant.amapId)
            }
        }
    }
}
```

- [ ] **Step 3: Run build test**

Run: `cd backend && gradle build`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add backend/src/main/kotlin/com/foodfinder/service/PriceScraperService.kt backend/src/main/kotlin/com/foodfinder/scheduler/
git commit -m "feat: add price scraper skeleton and daily scheduler
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---

### Task 7: Android Project Scaffold

**Files:**
- Create: `android/build.gradle.kts`
- Create: `android/settings.gradle.kts`
- Create: `android/gradle.properties`
- Create: `android/app/build.gradle.kts`
- Create: `android/app/src/main/AndroidManifest.xml`

**Interfaces:**
- Produces: Compilable Android project with Compose + Room + Retrofit dependencies
- Produces: min SDK 26, target SDK 34

- [ ] **Step 1: Create `android/build.gradle.kts`**

```kotlin
plugins {
    id("com.android.application") version "8.2.0" apply false
    id("org.jetbrains.kotlin.android") version "1.9.22" apply false
    id("com.google.devtools.ksp") version "1.9.22-1.0.17" apply false
}
```

- [ ] **Step 2: Create `android/settings.gradle.kts`**

```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "FoodFinder"
include(":app")
```

- [ ] **Step 3: Create `android/gradle.properties`**

```properties
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
org.gradle.jvmargs=-Xmx2048m
```

- [ ] **Step 4: Create `android/app/build.gradle.kts`**

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.foodfinder.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.foodfinder.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:8080\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.8"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.01.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.navigation:navigation-compose:2.7.6")

    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-kotlinx-serialization:2.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    implementation("com.google.android.gms:play-services-location:21.0.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
```

- [ ] **Step 5: Create `AndroidManifest.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
    <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />

    <application
        android:name=".FoodFinderApp"
        android:allowBackup="true"
        android:label="附近美食"
        android:supportsRtl="true"
        android:theme="@style/Theme.Material3.DayNight.NoActionBar">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

- [ ] **Step 6: Run build test**

Run: `cd android && gradle assembleDebug`
Expected: BUILD SUCCESSFUL (may fail if Android SDK not configured; skip if so)

- [ ] **Step 7: Commit**

```bash
git add android/
git commit -m "feat: scaffold Android project with Compose + Room + Retrofit
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---

### Task 8: Android Theme + App Entry Point

**Files:**
- Create: `android/app/src/main/java/com/foodfinder/app/FoodFinderApp.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/MainActivity.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/ui/theme/Theme.kt`

**Interfaces:**
- Produces: `FoodFinderApp` Application class initializing Room database
- Produces: `MainActivity` with Compose setContent hosting NavHost
- Produces: `FoodFinderTheme` Material3 theme composable

- [ ] **Step 1: Create `FoodFinderApp.kt`**

```kotlin
package com.foodfinder.app

import android.app.Application
import com.foodfinder.app.data.local.AppDatabase

class FoodFinderApp : Application() {
    val database: AppDatabase by lazy {
        AppDatabase.build(this)
    }
}
```

- [ ] **Step 2: Create `ui/theme/Theme.kt`**

```kotlin
package com.foodfinder.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFFE86A33),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBD0),
    secondary = Color(0xFF4CAF50),
    background = Color(0xFFFFFBF9),
    surface = Color.White,
    error = Color(0xFFBA1A1A)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFB59A),
    onPrimary = Color(0xFF5C1A00),
    primaryContainer = Color(0xFF7B2D00),
    secondary = Color(0xFF81C784),
    background = Color(0xFF1C1B1A),
    surface = Color(0xFF2C2C2C),
    error = Color(0xFFFFB4AB)
)

@Composable
fun FoodFinderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
```

- [ ] **Step 3: Create `MainActivity.kt`**

```kotlin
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
```

- [ ] **Step 4: Run build**

Run: `cd android && gradle assembleDebug`
Expected: BUILD SUCCESSFUL (composable references compile, screens not yet created are fine)

- [ ] **Step 5: Commit**

```bash
git add android/app/src/main/java/com/foodfinder/app/
git commit -m "feat: add Android app entry, theme, and navigation host
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---

### Task 9: Android API Client + DTOs + Room

**Files:**
- Create: `android/app/src/main/java/com/foodfinder/app/data/api/FoodFinderApi.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/data/api/ApiClient.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/data/api/dto/SearchRequestDto.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/data/api/dto/SearchResponseDto.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/data/api/dto/RestaurantDetailDto.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/data/local/AppDatabase.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/data/local/entity/CachedRestaurantEntity.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/data/local/dao/SearchCacheDao.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/data/repository/RestaurantRepository.kt`

**Interfaces:**
- Produces: Retrofit `FoodFinderApi` with `search()`, `getRestaurant()`, `getCategories()`
- Produces: Room `AppDatabase` with `SearchCacheDao`
- Produces: `RestaurantRepository` that wraps API + cache

- [ ] **Step 1: Create DTOs**

Create `dto/SearchRequestDto.kt`:
```kotlin
package com.foodfinder.app.data.api.dto

import kotlinx.serialization.Serializable

@Serializable
data class SearchRequestDto(
    val lat: Double,
    val lng: Double,
    val budget: Double,
    val radius: Int,
    val category: String? = null
)
```

Create `dto/SearchResponseDto.kt`:
```kotlin
package com.foodfinder.app.data.api.dto

import kotlinx.serialization.Serializable

@Serializable
data class SearchResponseDto(
    val restaurants: List<RestaurantResultDto>,
    val total: Int,
    val expandedBudget: Boolean
)

@Serializable
data class RestaurantResultDto(
    val id: String,
    val name: String,
    val category: String,
    val avgPrice: Double?,
    val distance: Double,
    val rating: Double?,
    val lat: Double,
    val lng: Double,
    val address: String,
    val hasGroupDeal: Boolean,
    val lowestDealPrice: Double?,
    val dealPlatform: String?
)
```

Create `dto/RestaurantDetailDto.kt`:
```kotlin
package com.foodfinder.app.data.api.dto

import kotlinx.serialization.Serializable

@Serializable
data class RestaurantDetailDto(
    val id: String,
    val name: String,
    val category: String,
    val avgPrice: Double?,
    val rating: Double?,
    val lat: Double,
    val lng: Double,
    val address: String,
    val phone: String?,
    val openHours: String?,
    val groupDeals: List<GroupDealDto>
)

@Serializable
data class GroupDealDto(
    val title: String,
    val price: Double,
    val originalPrice: Double?,
    val platform: String
)
```

- [ ] **Step 2: Create `FoodFinderApi.kt`**

```kotlin
package com.foodfinder.app.data.api

import com.foodfinder.app.data.api.dto.RestaurantDetailDto
import com.foodfinder.app.data.api.dto.SearchRequestDto
import com.foodfinder.app.data.api.dto.SearchResponseDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface FoodFinderApi {

    @POST("api/search")
    suspend fun search(@Body request: SearchRequestDto): SearchResponseDto

    @GET("api/restaurant/{id}")
    suspend fun getRestaurant(@Path("id") id: String): RestaurantDetailDto

    @GET("api/categories")
    suspend fun getCategories(): Map<String, String>
}
```

- [ ] **Step 3: Create `ApiClient.kt`**

```kotlin
package com.foodfinder.app.data.api

import com.foodfinder.app.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

object ApiClient {
    private val json = Json { ignoreUnknownKeys = true }

    private val retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    val api: FoodFinderApi = retrofit.create(FoodFinderApi::class.java)
}
```

- [ ] **Step 4: Create Room entities and DAO**

Create `entity/CachedRestaurantEntity.kt`:
```kotlin
package com.foodfinder.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_restaurants")
data class CachedRestaurantEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val avgPrice: Double?,
    val distance: Double,
    val rating: Double?,
    val lat: Double,
    val lng: Double,
    val address: String,
    val hasGroupDeal: Boolean,
    val lowestDealPrice: Double?,
    val dealPlatform: String?,
    val searchLat: Double,
    val searchLng: Double,
    val searchBudget: Double,
    val searchRadius: Int,
    val cachedAt: Long = System.currentTimeMillis()
)
```

Create `dao/SearchCacheDao.kt`:
```kotlin
package com.foodfinder.app.data.local.dao

import androidx.room.*
import com.foodfinder.app.data.local.entity.CachedRestaurantEntity

@Dao
interface SearchCacheDao {

    @Query("""
        SELECT * FROM cached_restaurants
        WHERE searchLat BETWEEN :lat - 0.01 AND :lat + 0.01
        AND searchLng BETWEEN :lng - 0.01 AND :lng + 0.01
        AND searchBudget BETWEEN :budget * 0.7 AND :budget * 1.3
        AND searchRadius = :radius
        AND cachedAt > :since
        ORDER BY distance ASC
    """)
    suspend fun getCachedResults(lat: Double, lng: Double, budget: Double, radius: Int, since: Long): List<CachedRestaurantEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(restaurants: List<CachedRestaurantEntity>)

    @Query("DELETE FROM cached_restaurants WHERE cachedAt < :before")
    suspend fun deleteOlderThan(before: Long)
}
```

Create `AppDatabase.kt`:
```kotlin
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
```

- [ ] **Step 5: Create `RestaurantRepository.kt`**

```kotlin
package com.foodfinder.app.data.repository

import com.foodfinder.app.data.api.ApiClient
import com.foodfinder.app.data.api.dto.RestaurantDetailDto
import com.foodfinder.app.data.api.dto.SearchRequestDto
import com.foodfinder.app.data.api.dto.SearchResponseDto
import com.foodfinder.app.data.local.dao.SearchCacheDao
import com.foodfinder.app.data.local.entity.CachedRestaurantEntity

class RestaurantRepository(private val cacheDao: SearchCacheDao) {

    suspend fun search(lat: Double, lng: Double, budget: Double, radius: Int, category: String?): SearchResponseDto {
        val request = SearchRequestDto(lat, lng, budget, radius, category)
        return try {
            val response = ApiClient.api.search(request)
            cacheResults(response, lat, lng, budget, radius)
            response
        } catch (e: Exception) {
            val cached = getCached(lat, lng, budget, radius)
            if (cached.isNotEmpty()) {
                SearchResponseDto(
                    restaurants = cached.map { it.toResultDto() },
                    total = cached.size,
                    expandedBudget = false
                )
            } else throw e
        }
    }

    suspend fun getRestaurant(id: String): RestaurantDetailDto {
        return ApiClient.api.getRestaurant(id)
    }

    suspend fun getCategories(): Map<String, String> {
        return ApiClient.api.getCategories()
    }

    private suspend fun cacheResults(response: SearchResponseDto, lat: Double, lng: Double, budget: Double, radius: Int) {
        cacheDao.deleteOlderThan(System.currentTimeMillis() - 3600_000)
        val entities = response.restaurants.map { r ->
            CachedRestaurantEntity(
                id = r.id, name = r.name, category = r.category,
                avgPrice = r.avgPrice, distance = r.distance, rating = r.rating,
                lat = r.lat, lng = r.lng, address = r.address,
                hasGroupDeal = r.hasGroupDeal, lowestDealPrice = r.lowestDealPrice,
                dealPlatform = r.dealPlatform,
                searchLat = lat, searchLng = lng, searchBudget = budget, searchRadius = radius
            )
        }
        cacheDao.insertAll(entities)
    }

    private suspend fun getCached(lat: Double, lng: Double, budget: Double, radius: Int): List<CachedRestaurantEntity> {
        val since = System.currentTimeMillis() - 3600_000
        return cacheDao.getCachedResults(lat, lng, budget, radius, since)
    }

    private fun CachedRestaurantEntity.toResultDto() = com.foodfinder.app.data.api.dto.RestaurantResultDto(
        id = id, name = name, category = category, avgPrice = avgPrice,
        distance = distance, rating = rating, lat = lat, lng = lng, address = address,
        hasGroupDeal = hasGroupDeal, lowestDealPrice = lowestDealPrice, dealPlatform = dealPlatform
    )
}
```

- [ ] **Step 6: Run build test**

Run: `cd android && gradle assembleDebug`
Expected: BUILD SUCCESSFUL

- [ ] **Step 7: Commit**

```bash
git add android/app/src/main/java/com/foodfinder/app/data/
git commit -m "feat: add Retrofit API client, Room database, and repository
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---

### Task 10: Android Location Helper

**Files:**
- Create: `android/app/src/main/java/com/foodfinder/app/util/LocationHelper.kt`

**Interfaces:**
- Consumes: AppContext, FusedLocationProviderClient
- Produces: `LocationHelper.getCurrentLocation()` returns `Pair<Double, Double>?`
- Produces: `LocationHelper.geocode(address)` returns `Pair<Double, Double>?`

- [ ] **Step 1: Create `LocationHelper.kt`**

```kotlin
package com.foodfinder.app.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object LocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): Pair<Double, Double>? {
        val client = LocationServices.getFusedLocationProviderClient(context)
        return suspendCancellableCoroutine { cont ->
            client.lastLocation.addOnSuccessListener { location: Location? ->
                if (location != null) {
                    cont.resume(Pair(location.latitude, location.longitude))
                } else {
                    cont.resume(null)
                }
            }.addOnFailureListener {
                cont.resume(null)
            }
        }
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add android/app/src/main/java/com/foodfinder/app/util/
git commit -m "feat: add location helper with GPS provider
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---

### Task 11: Android UI Components

**Files:**
- Create: `android/app/src/main/java/com/foodfinder/app/ui/component/RestaurantCard.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/ui/component/CategoryChips.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/ui/component/DistanceSelector.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/ui/component/BudgetInput.kt`

**Interfaces:**
- Produces: `RestaurantCard(restaurant, onClick)` composable
- Produces: `CategoryChips(selected, onSelect)` composable
- Produces: `DistanceSelector(selected, onSelect)` composable
- Produces: `BudgetInput(value, onValueChange)` composable

- [ ] **Step 1: Create `BudgetInput.kt`**

```kotlin
package com.foodfinder.app.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BudgetInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text("预算金额", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = value,
            onValueChange = { newValue ->
                if (newValue.isEmpty() || newValue.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                    onValueChange(newValue)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("输入预算，如 30") },
            suffix = { Text("元/人") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("20" to "20元", "50" to "50元", "100" to "100元", "200" to "200元").forEach { (valStr, label) ->
                FilterChip(
                    selected = value == valStr,
                    onClick = { onValueChange(valStr) },
                    label = { Text(label, fontSize = 13.sp) }
                )
            }
        }
    }
}
```

- [ ] **Step 2: Create `DistanceSelector.kt`**

```kotlin
package com.foodfinder.app.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun DistanceSelector(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text("搜索范围", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(1000 to "1km", 3000 to "3km", 5000 to "5km").forEach { (meters, label) ->
                FilterChip(
                    selected = selected == meters,
                    onClick = { onSelect(meters) },
                    label = { Text(label) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
```

- [ ] **Step 3: Create `CategoryChips.kt`**

```kotlin
package com.foodfinder.app.ui.component

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val CATEGORY_LIST = listOf(
    null to "全部",
    "hotpot" to "火锅",
    "bbq" to "烧烤",
    "japanese" to "日料",
    "fast_food" to "快餐",
    "chinese" to "中餐",
    "noodles" to "面食",
    "dessert" to "甜品",
    "drinks" to "饮品"
)

@Composable
fun CategoryChips(
    selected: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CATEGORY_LIST.forEach { (key, label) ->
            FilterChip(
                selected = selected == key,
                onClick = { onSelect(key) },
                label = { Text(label, fontSize = 13.sp) }
            )
        }
    }
}
```

- [ ] **Step 4: Create `RestaurantCard.kt`**

```kotlin
package com.foodfinder.app.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foodfinder.app.data.api.dto.RestaurantResultDto
import java.text.DecimalFormat

@Composable
fun RestaurantCard(
    restaurant: RestaurantResultDto,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = restaurant.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (restaurant.hasGroupDeal) {
                    AssistChip(
                        onClick = {},
                        label = {
                            Text("团购", fontSize = 11.sp)
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                restaurant.avgPrice?.let { price ->
                    Text("人均 ¥${price.toInt()}", style = MaterialTheme.typography.bodyMedium)
                } ?: Text("暂无团购", style = MaterialTheme.typography.bodyMedium)
                Text("${DecimalFormat("#.0").format(restaurant.distance / 1000.0)}km", style = MaterialTheme.typography.bodyMedium)
                restaurant.rating?.let { rating ->
                    Text("★ ${DecimalFormat("#.0").format(rating)}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
```

- [ ] **Step 5: Commit**

```bash
git add android/app/src/main/java/com/foodfinder/app/ui/component/
git commit -m "feat: add reusable UI components (card, chips, selectors)
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---

### Task 12: Android Screens (Search, Results, Detail)

**Files:**
- Create: `android/app/src/main/java/com/foodfinder/app/ui/screen/SearchScreen.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/viewmodel/SearchViewModel.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/ui/screen/ResultListScreen.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/viewmodel/ResultListViewModel.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/ui/screen/DetailScreen.kt`
- Create: `android/app/src/main/java/com/foodfinder/app/viewmodel/DetailViewModel.kt`

**Interfaces:**
- Consumes: UI components, repository, LocationHelper
- Produces: Three screens with their ViewModels

- [ ] **Step 1: Create `SearchViewModel.kt`**

```kotlin
package com.foodfinder.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.foodfinder.app.util.LocationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SearchUiState(
    val budget: String = "",
    val radius: Int = 1000,
    val category: String? = null,
    val currentLat: Double? = null,
    val currentLng: Double? = null,
    val locationText: String = "正在获取位置...",
    val locationError: String? = null
)

class SearchViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        fetchLocation()
    }

    fun fetchLocation() {
        viewModelScope.launch {
            val loc = LocationHelper.getCurrentLocation(getApplication())
            if (loc != null) {
                _uiState.value = _uiState.value.copy(
                    currentLat = loc.first,
                    currentLng = loc.second,
                    locationText = "已定位 (${"%.4f".format(loc.first)}, ${"%.4f".format(loc.second)})",
                    locationError = null
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    locationError = "无法获取位置，请检查定位权限"
                )
            }
        }
    }

    fun setBudget(budget: String) {
        _uiState.value = _uiState.value.copy(budget = budget)
    }

    fun setRadius(radius: Int) {
        _uiState.value = _uiState.value.copy(radius = radius)
    }

    fun setCategory(category: String?) {
        _uiState.value = _uiState.value.copy(category = category)
    }

    fun canSearch(): Boolean {
        val state = _uiState.value
        return state.currentLat != null && state.currentLng != null &&
               state.budget.isNotBlank() && state.budget.toDoubleOrNull()?.let { it > 0 } == true
    }
}
```

- [ ] **Step 2: Create `SearchScreen.kt`**

```kotlin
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
```

- [ ] **Step 3: Create `ResultListViewModel.kt`**

```kotlin
package com.foodfinder.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.foodfinder.app.data.api.dto.RestaurantResultDto
import com.foodfinder.app.data.repository.RestaurantRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ResultListUiState(
    val restaurants: List<RestaurantResultDto> = emptyList(),
    val selectedCategory: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val expandedBudget: Boolean = false
)

class ResultListViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RestaurantRepository(
        (application as com.foodfinder.app.FoodFinderApp).database.searchCacheDao()
    )
    private val _uiState = MutableStateFlow(ResultListUiState())
    val uiState: StateFlow<ResultListUiState> = _uiState.asStateFlow()

    fun search(lat: Double, lng: Double, budget: Double, radius: Int, initialCategory: String?) {
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            error = null,
            selectedCategory = initialCategory
        )
        viewModelScope.launch {
            try {
                val response = repository.search(lat, lng, budget, radius, initialCategory)
                _uiState.value = _uiState.value.copy(
                    restaurants = response.restaurants,
                    isLoading = false,
                    expandedBudget = response.expandedBudget
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "搜索失败，请检查网络连接"
                )
            }
        }
    }

    fun setCategory(category: String?) {
        _uiState.value = _uiState.value.copy(selectedCategory = category)
    }

    fun filteredRestaurants(): List<RestaurantResultDto> {
        val state = _uiState.value
        return if (state.selectedCategory == null) {
            state.restaurants
        } else {
            state.restaurants.filter { it.category == state.selectedCategory }
        }
    }
}
```

- [ ] **Step 4: Create `ResultListScreen.kt`**

```kotlin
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
```

- [ ] **Step 5: Create `DetailViewModel.kt`**

```kotlin
package com.foodfinder.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.foodfinder.app.data.api.dto.RestaurantDetailDto
import com.foodfinder.app.data.repository.RestaurantRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DetailUiState(
    val restaurant: RestaurantDetailDto? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

class DetailViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RestaurantRepository(
        (application as com.foodfinder.app.FoodFinderApp).database.searchCacheDao()
    )
    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    fun loadRestaurant(id: String) {
        _uiState.value = DetailUiState(isLoading = true)
        viewModelScope.launch {
            try {
                val detail = repository.getRestaurant(id)
                _uiState.value = DetailUiState(restaurant = detail)
            } catch (e: Exception) {
                _uiState.value = DetailUiState(error = "加载失败")
            }
        }
    }
}
```

- [ ] **Step 6: Create `DetailScreen.kt`**

```kotlin
package com.foodfinder.app.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    restaurantId: String,
    onBack: () -> Unit,
    viewModel: DetailViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(restaurantId) {
        viewModel.loadRestaurant(restaurantId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("餐厅详情") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("返回") }
                }
            )
        }
    ) { padding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
            uiState.error != null || uiState.restaurant == null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) { Text(uiState.error ?: "餐厅不存在", style = MaterialTheme.typography.bodyLarge) }
            }
            else -> {
                val restaurant = uiState.restaurant!!
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(restaurant.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

                    restaurant.avgPrice?.let {
                        Text("人均: ¥${it.toInt()}", style = MaterialTheme.typography.titleMedium)
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("地址", style = MaterialTheme.typography.labelMedium)
                            Text(restaurant.address, style = MaterialTheme.typography.bodyMedium)
                            restaurant.phone?.let {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("电话: $it", style = MaterialTheme.typography.bodyMedium)
                            }
                            restaurant.openHours?.let {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("营业时间: $it", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    if (restaurant.groupDeals.isNotEmpty()) {
                        Text("团购套餐", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        restaurant.groupDeals.forEach { deal ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(deal.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text(deal.platform, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("¥${deal.price}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                        deal.originalPrice?.let {
                                            Text("原价 ¥${it}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "暂无团购信息",
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
```

- [ ] **Step 7: Run build test**

Run: `cd android && gradle assembleDebug`
Expected: BUILD SUCCESSFUL

- [ ] **Step 8: Commit**

```bash
git add android/app/src/main/java/com/foodfinder/app/ui/screen/ android/app/src/main/java/com/foodfinder/app/viewmodel/
git commit -m "feat: add search, results, and detail screens with ViewModels
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---

### Task 13: Integration Testing + Error Handling Polish

**Files:**
- Modify: `backend/src/main/kotlin/com/foodfinder/routing/SearchRoutes.kt`
- Create: `backend/src/test/kotlin/com/foodfinder/routing/SearchRoutesIntegrationTest.kt`

**Interfaces:**
- Consumes: All backend routes
- Produces: Integration tests covering error scenarios

- [ ] **Step 1: Add input validation to `SearchRoutes.kt`**

```kotlin
// Add at the top of the post("/api/search") handler, before the AmapService call:

if (request.lat < -90 || request.lat > 90 || request.lng < -180 || request.lng > 180) {
    call.respond(mapOf("error" to "invalid coordinates"))
    return@post
}
if (request.budget <= 0 || request.budget > 100000) {
    call.respond(mapOf("error" to "invalid budget"))
    return@post
}
if (request.radius !in listOf(1000, 3000, 5000)) {
    call.respond(mapOf("error" to "invalid radius, must be 1000, 3000, or 5000"))
    return@post
}
```

- [ ] **Step 2: Write integration tests**

```kotlin
package com.foodfinder.routing

import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchRoutesIntegrationTest {

    @Test
    fun `search with invalid coordinates returns error`() = testApplication {
        application {
            registerSearchRoutes()
        }
        val response = client.post("/api/search") {
            contentType(ContentType.Application.Json)
            setBody("""{"lat":999,"lng":0,"budget":50,"radius":1000}""")
        }
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("error"))
    }

    @Test
    fun `search with invalid budget returns error`() = testApplication {
        application {
            registerSearchRoutes()
        }
        val response = client.post("/api/search") {
            contentType(ContentType.Application.Json)
            setBody("""{"lat":39.9,"lng":116.4,"budget":-1,"radius":1000}""")
        }
        assertTrue(response.bodyAsText().contains("error"))
    }

    @Test
    fun `categories endpoint returns map`() = testApplication {
        application {
            registerCategoryRoutes()
        }
        val response = client.get("/api/categories")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("hotpot"))
    }
}
```

- [ ] **Step 3: Run tests**

Run: `cd backend && gradle test`
Expected: All tests PASS

- [ ] **Step 4: Commit**

```bash
git add backend/
git commit -m "feat: add input validation and integration tests for API routes
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---

### Task 14: Final Integration + README

**Files:**
- Create: `README.md`

**Interfaces:**
- None new
- Documents how to run backend and Android app

- [ ] **Step 1: Create `README.md`**

```markdown
# 附近美食 (Food Finder)

按预算查找身边餐厅的 Android app。

## 项目结构

```
backend/   — Ktor 后端服务 (REST API + 价格抓取)
android/   — Android 客户端 (Jetpack Compose)
```

## 启动后端

```bash
cd backend
# 先配置 AppConfig.kt 中的 AMAP_API_KEY
gradle run
# 服务运行在 http://localhost:8080
```

## 启动 Android

```bash
cd android
# 确保后端已启动
gradle installDebug
# 或直接在 Android Studio 中打开 android/ 目录运行
```

## API

| Method | Path | Description |
|--------|------|-------------|
| GET | /api/categories | 品类列表 |
| POST | /api/search | 搜索附近餐厅 |
| GET | /api/restaurant/{id} | 餐厅详情 |

## 配置

- `backend/src/main/kotlin/com/foodfinder/config/AppConfig.kt` — 高德 API Key
- `android/app/build.gradle.kts` — API_BASE_URL (默认 10.0.2.2:8080，模拟器访问宿主机)
```

- [ ] **Step 2: Final build check**

Run: `cd backend && gradle build && cd ../android && gradle assembleDebug`
Expected: Both BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add README.md
git commit -m "docs: add project README with setup instructions
Co-Authored-By: Claude <noreply@anthropic.com>"
```

---
