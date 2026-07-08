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
