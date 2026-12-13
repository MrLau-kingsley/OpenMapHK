首個公開版本：純香港、只用地政總署開放數據的 2D／3D 地圖 App。

## 功能

- **2D 地圖**：地政總署地形圖／航拍圖切換（raster 圖磚 z10–20）、繁中地名標籤、離線快取
- **地點搜尋**：`locationSearch` API，具載入／失敗重試／無結果三態
- **點選詳情**：地址、HK80／WGS84 座標、地段編號（如 GLA-HK 1210）、附近設施 60 項連距離
- **步行路線**：三維行人路網（PedRoute solve），顯示總距離、時間與逐段指示
- **3D 模式**：CesiumJS 1.135 打包進 assets，航拍地球 + 地政總署 3D Tiles 建築，可傾斜、可點建築回 2D 詳情
- **設定**：資料語言（繁中／English）、快取大小與清除、資料來源與授權聲明

## 安裝

- 套件名 `com.wifi.openmap`，minSdk 31（Android 12+），targetSdk 37
- 已用 v2 簽章簽名，可直接側載安裝；如先前裝過 debug 版需先解除安裝
- SHA-256：見 `OpenMapHK-1.0-release.apk.sha256`

## 仍需 API Key 的部分

街景 360、室內地圖、3D Spatial Data 需要地政總署免費 key，UI 入口已預留並顯示說明；申請信見 repo 內 `docs/3d-api-key-申請.md`。

## 已知限制

- 向量圖磚只到 z15，故底圖採 raster
- 三維行人路網覆蓋範圍有限，離開範圍會提示
- 資料來自政府開放數據，非官方 App；地圖畫面已標示「© 地政總署 Lands Department」