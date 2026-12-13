# 3D API Key 申請（可直接寄出）

收件人：`3dmap@landsd.gov.hk`（地政總署測繪處）
費用：免費
回覆時間：一般 3–5 個工作日

需要 Key 的服務：

- 3D Visualisation Map API（三維可視化地圖）
- 3D Spatial Data API（三維空間數據）
- 3D Indoor Map API（室內地圖）
- Streetscape 360 API（街景 360，另需官方 JavaScript SDK）
- 3D Pedestrian Route Search API（三維行人路線搜尋；現時 `PedRoute` 端點免 Key 亦可用）

---

Subject: Request for API Key – 3D Visualisation Map / 3D Spatial Data / 3D Indoor Map / Streetscape 360 / 3D Pedestrian Route Search

Dear Sir/Madam,

I am developing a non-commercial Android application that displays Hong Kong's 3D Visualisation Map and related spatial data for public use, using the Lands Department Map APIs.

I would like to request free API keys for the following services: 3D Visualisation Map API, 3D Spatial Data API, 3D Indoor Map API, Streetscape 360 API and 3D Pedestrian Route Search API.

Intended use: an Android app for viewing and exploring Hong Kong locations in 2D/3D, showing facility details, nearby facilities, indoor layouts and pedestrian routes.

The app will display the required "Map from Lands Department" attribution, respect the rate limits and terms of use, and will not be distributed as an official government product.

Contact: [姓名] / [電話] / [電郵]

Thank you.

[署名]

---

## 取得 Key 之後

1. 在專案根目錄的 `local.properties`（或 `gradle.properties`）加入：

   ```properties
   HK3D_API_KEY=你的key
   ```

2. 重新建置。`app/build.gradle.kts` 會寫入 `BuildConfig.HK3D_API_KEY`，3D 頁的 `loadTiles()` 會自動帶 `?key=`。
3. 街景 360 與室內地圖另外需要官方 JavaScript SDK（`Streetscape360`、`IndoorMap`），到時把 SDK 放進 `app/src/main/assets/web/`，再在 `cesium_viewer.html` 內接入即可（相關 UI 入口已在詳情頁預留）。