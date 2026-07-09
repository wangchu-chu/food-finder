# Food Finder (附近美食)

按预算查找身边餐厅的 Android App。输入预算金额，根据 GPS 定位搜索附近餐厅，综合价格匹配度、距离和评分排序推荐。

## 功能

- **GPS 定位** — 自动获取当前位置，地图预览确认定位
- **预算搜索** — 输入人均预算，按价格匹配度 + 距离综合排序
- **自由距离** — 自定义搜索范围（0.5km ~ 50km）
- **随机选店** — 纠结时帮你随机挑一家，轮播动画效果
- **商家详情** — 多图浏览、地址、电话、营业时间
- **高德导航** — 详情页一键跳转导航
- **远程访问** — 搭配 ngrok 内网穿透，手机用流量也能用

## 项目结构

```
backend/   — Ktor 后端 (REST API + 高德地图代理)
android/   — Android 客户端 (Jetpack Compose)
```

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Kotlin + Ktor + SQLite |
| 客户端 | Kotlin + Jetpack Compose + Room + Retrofit + Coil |
| 地图 | 高德地图 Web API |
| 穿透 | ngrok (可选) |

## 快速开始

### 1. 获取高德 API Key

去 [高德开放平台](https://console.amap.com) 注册，创建应用，选择 **Web服务**，获取 Key。

### 2. 配置后端

编辑 `backend/src/main/kotlin/com/foodfinder/config/AppConfig.kt`：

```kotlin
const val AMAP_API_KEY = "你的高德Key"
```

### 3. 启动后端

```bash
cd backend
gradlew.bat run        # Windows
# 或 ./gradlew run     # macOS / Linux
```

服务运行在 `http://localhost:9090`

### 4. 运行 Android App

在 Android Studio 中打开 `android/` 目录，同步 Gradle，点击 Run。

或者命令行构建：
```bash
cd android
gradlew.bat assembleDebug -x compileDebugJavaWithJavac
```

### 5. 远程访问 (手机流量使用)

下载 [ngrok](https://ngrok.com/download) 并注册免费账号，将 `ngrok.exe` 放到项目根目录。

双击 `启动服务.bat` 一键启动后端 + ngrok，获取公网地址填入 App 设置（齿轮图标）。

## API 接口

| Method | Path | 说明 |
|--------|------|------|
| GET | `/api/categories` | 品类列表 |
| POST | `/api/search` | 搜索附近餐厅 |
| POST | `/api/geocode` | 地址转坐标 |
| GET | `/api/restaurant/{id}` | 餐厅详情 |
| GET | `/api/map` | 获取静态地图 URL |

### 搜索请求体

```json
{
  "lat": 39.9150,
  "lng": 116.4040,
  "budget": 60,
  "radius": 3000,
  "category": "hotpot"
}
```

## 配置

| 文件 | 说明 |
|------|------|
| `backend/.../AppConfig.kt` | 高德 API Key、服务端口、数据库路径 |
| `android/app/build.gradle.kts` | API_BASE_URL (默认 localhost:9090) |

App 内也可以通过设置页面（齿轮图标）动态修改服务器地址，无需重新打包。

## License

MIT
