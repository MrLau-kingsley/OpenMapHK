# 第三方元件與資料來源

本專案（OpenMap HK）以 MIT 授權發佈，但當中的第三方元件與資料受各自條款約束。

## 程式庫

| 元件 | 版本 | 授權 | 用途 |
| --- | --- | --- | --- |
| CesiumJS | 1.135.0 | Apache-2.0 | 3D 地球與 3D Tiles 渲染（`app/src/main/assets/web/Cesium/`） |
| MapLibre Native Android | 13.8.0 | BSD-2-Clause | 2D 向量／光柵地圖渲染 |
| OkHttp | 4.12.0 | Apache-2.0 | HTTP 客戶端與磁碟快取 |
| Kotlin Coroutines | 1.10.2 | Apache-2.0 | 非同步 |
| AndroidX / Jetpack Compose | BOM | Apache-2.0 | UI |

CesiumJS 以原樣打包，`app/src/main/assets/web/Cesium/LICENSE` 為其原始授權文本。

## 地圖與空間資料

所有地圖圖磚、地名標籤、地點搜尋、附近設施、地段資料、三維建築模型、三維行人路網均來自 **地政總署測繪處（Lands Department, Survey and Mapping Office）** 的開放數據與 Map API：

- 地圖 API：<https://www.map.gov.hk/gm/>
- 三維地圖：<https://3d.map.gov.hk/>
- 開放數據平台：<https://data.gov.hk/>

資料版權屬香港特別行政區政府，依 data.gov.hk 的開放數據條款使用；本 App 已於地圖畫面標示「© 地政總署 Lands Department｜開放數據」。

本專案為非官方作品，與香港特別行政區政府及地政總署無任何隸屬或認可關係。

## 商標

「香港三維地圖 / OpenMap HK」為本專案名稱。其他商標（Cesium、MapLibre 等）屬各自擁有人。