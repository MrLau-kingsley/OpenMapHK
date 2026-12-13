# 香港三維地圖 OpenMap HK

[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%2012%2B-3ddc84.svg)]()
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff.svg)]()

一個只用地政總署開放數據／Map API 的香港地圖 Android App：
2D 地形圖／航拍圖瀏覽、地點搜尋、點選查看建築物與設施、附近設施、三維行人路網步行路線，
加上 CesiumJS 三維地球 + 地政總署 3D Tiles 建築模型。

非官方 App，資料版權屬地政總署（Lands Department），依 data.gov.hk 開放數據條款使用。

## 畫面

| 2D 地形圖 | 搜尋 | 地點詳情 | 附近設施 |
| --- | --- | --- | --- |
| ![](docs/screenshots/01-map-topo.png) | ![](docs/screenshots/02-search.png) | ![](docs/screenshots/03-place-detail.png) | ![](docs/screenshots/09-nearby.png) |

| 步行路線 | 3D 鳥瞰 | 3D 建築模型（傾斜） | 設定 |
| --- | --- | --- | --- |
| ![](docs/screenshots/04-walking-route.png) | ![](docs/screenshots/06-3d-aerial.png) | ![](docs/screenshots/07-3d-buildings.png) | ![](docs/screenshots/08-settings.png) |

## 功能

| 功能 | 說明 | 資料來源 |
| --- | --- | --- |
| 2D 底圖 | 地形圖 / 航拍圖切換、地名標籤、離線快取 | `mapapi.hkmapservice.gov.hk/gs/api/v1.0.0/xyz/...` |
| 地點搜尋 | 中英文關鍵字、350ms debounce、載入／錯誤／無結果狀態 | `www.map.gov.hk/gs/api/v1.0.0/locationSearch` |
| 點選查詢 | 點地圖 → 建築物名稱／地址／樓層／設施分組／地段 | `.../identify` |
| 附近設施 | 周邊設施清單，附距離（米／公里）與類別 | `.../searchNearby` |
| 步行路線 | 三維行人路網（含室內通道／港鐵站），逐段指示 | `mapapi.hkmapservice.gov.hk/PedRoute/NAServer/route/solve` |
| 3D 模式 | CesiumJS 地球（香港航拍）＋ 3D Tiles 建築模型，可拖曳旋轉、傾斜、點選回 2D | `data.map.gov.hk/api/3d-data/3dtiles/f2/tileset.json` |
| 定位 | GPS／網絡定位，權限流程、我的位置標記 | Android LocationManager |
| 設定 | 資料語言（中／英）、快取大小與清除、資料來源聲明 | 本地 SharedPreferences |

### 需要 API Key 的部分（已預留接口）

以下三項由地政總署以 Key 授權，未持有 Key 時 App 會顯示說明並可跳轉 Open3Dhk 瀏覽：

- 3D Spatial Data API（三維空間數據查詢）
- 3D Indoor Map API（室內地圖）
- Streetscape 360 API（街景 360 串流，另需官方 JavaScript SDK）

申請：電郵 `3dmap@landsd.gov.hk`（免費）。取得後在 `local.properties` 或 `gradle.properties` 加入：

```properties
HK3D_API_KEY=你的key
```

`app/build.gradle.kts` 會把它寫入 `BuildConfig.HK3D_API_KEY`，3D 頁自動帶上。

## 架構

單一 `:app` 模組，按功能分包（避免 AGP 9 新 DSL 下的多模組風險）：

```
com.wifi.openmap
├── MainActivity.kt          # sealed Screen 導航：Map / Settings / Three
├── core
│   ├── Geo.kt               # GeoPoint / Hk80Point / GeoMath / LocalHk80Frame
│   ├── Models.kt            # Place / PlaceDetail / FacilityItem / NearbyItem / RoutePlan
│   ├── HkApi.kt             # OkHttp 客戶端 + 純解析函式（parseSearch/parseIdentify/...）
│   ├── Settings.kt          # SharedPreferences
│   ├── LocationHelper.kt    # 權限 + getCurrentLocation
│   └── Consts.kt
├── feature/map              # MapLibre 2D：MapCanvas、MapStyles、MapScreen、NoticeDialogs
├── feature/place            # 詳情 bottom sheet（概覽／附近）
├── feature/three            # WebView + Cesium、LocalAssetServer（本機 HTTP）、CORS 代理
├── feature/settings         # 設定／關於
└── ui/theme
```

### 幾個關鍵技術決定

1. **混合式 3D**：2D 用 MapLibre Native（快、省電、手勢好），3D 用 CesiumJS WebView（原生支援 3D Tiles）。不是用 MapLibre 硬做 3D。
2. **不用 Retrofit／Moshi／Hilt／Room**：整個 App 只加 `maplibre`、`okhttp`、`kotlinx-coroutines` 三個依賴，JSON 用 `org.json`，設定用 SharedPreferences，降低建置風險。
3. **Cesium 內建於 assets，並用本機 HTTP 服務載入**：Chromium 會拒絕 `file://` 頁面載入跨來源 Worker（`Refused to cross-origin redirects of the top-level worker script`），地球圖磚會永遠建不出來。`LocalAssetServer` 用 `http://127.0.0.1:<隨機埠>` 提供 `assets/web`，同源 Worker／fetch 才正常。
4. **`data.map.gov.hk` 沒有 `Access-Control-Allow-Origin`**：WebView 內用 `shouldInterceptRequest` 代抓 3D Tiles 並補上 CORS 標頭。
5. **不要自訂 User-Agent**：政府 API 的 WAF 對非白名單 UA 直接回 403（曾中招，`locationSearch` 全部 403），保持 OkHttp 預設 UA。

## 建置

需求：Android Studio（AGP 9.x、JDK 21）、Android SDK 37、minSdk 31。

```bash
./gradlew :app:assembleDebug          # 產出 app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest      # 11 個單元測試（解析 + 座標數學）
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

APK 約 89 MB，主要來自內建的 CesiumJS（21 MB assets）。

### Release 簽名版

```bash
./gradlew :app:assembleRelease        # 產出 app/build/outputs/apk/release/app-release.apk（已簽名、R8 精簡）
```

簽名資訊讀專案根目錄 `keystore.properties`（已被 `.gitignore` 排除，不進版本庫）：

```properties
storeFile=keystore/openmap-release.jks
storePassword=********
keyAlias=openmap
keyPassword=********
```

首次產生 keystore：

```bash
mkdir -p keystore
keytool -genkeypair -v -keystore keystore/openmap-release.jks -alias openmap \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=OpenMap HK, OU=Mobile, O=OpenMap, L=Hong Kong, ST=Hong Kong, C=HK"
```

Release 版經 R8 精簡後約 63 MB（較 debug 少 26 MB）。**這個 keystore 一旦遺失就無法再更新已上架的 App**，請自行備份。

> R8 注意：`app/proguard-rules.pro` 內保留了 `kotlin.**`／`kotlinx.**`／`org.maplibre.**`／`org.json.**` 及 `@JavascriptInterface` 方法。少了 kotlin 那條 release 會啟動即崩（`IllegalAccessError: Class kotlin.text.g ... is inaccessible`）。

## 測試

`app/src/test/java/com/wifi/openmap/core/`：

- `HkApiParseTest`：搜尋結果、點選詳情（含 HTML／JSON null 清理）、附近設施、步行路線（距離／時間／逐段指示）
- `GeoMathTest`：Haversine 距離、單位格式化、HK80 局部線性轉換往返誤差 < 3 m

## 已知限制

- 向量圖磚（`/vt/basemap`）實測只到 z15（z16 起回 204），所以底圖用 raster，z10–20。
- 舊域名 `mapapi.geodata.gov.hk` 將於 2027-03-15 停用，已全部改用 `mapapi.hkmapservice.gov.hk`。
- 3D Tiles 檔案較大，室內／街景要 Key；三維行人路網覆蓋範圍有限，離開覆蓋範圍會顯示提示。
- 座標：API 之間用 HK80（格網），顯示層用 WGS84，靠 `geodetic.gov.hk` 轉換；附近設施距離用局部線性近似。

## 授權與聲明

- 地圖圖磚、地名、地點資料、3D 模型、行人路網：© 地政總署 Lands Department，依 data.gov.hk 開放數據條款使用，須註明來源。
- CesiumJS：Apache-2.0。
- MapLibre Native：BSD-2-Clause。
- 本程式為第三方應用，並非香港特別行政區政府官方產品。
## 開源

本專案以 [MIT 授權](LICENSE) 發佈，歡迎 clone、改、開 issue 或 PR。

- 第三方元件與地圖資料來源見 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
- 想改功能：`feature/map`（2D 主畫面）、`feature/place`（詳情 sheet）、`feature/three`（Cesium 3D）、`core/HkApi.kt`（所有政府 API）
- 打包與簽名流程見 [docs/RELEASE.md](docs/RELEASE.md)
- 提交前請跑 `./gradlew :app:testDebugUnitTest`，並避免把 `keystore.properties`、`local.properties`、`HK3D_API_KEY` 推上來

### 已知限制

需要 API Key 才有完整功能的三項（街景 360、室內地圖、3D Spatial Data），申請方式見 [docs/3d-api-key-申請.md](docs/3d-api-key-申請.md)。
