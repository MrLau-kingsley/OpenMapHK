# Release 1.0 交付說明

## 檔案

| 檔案 | 大小 | 說明 |
| --- | --- | --- |
| `OpenMapHK-1.0-release.apk` | 63 MB | 已簽名，可直接安裝 |
| `OpenMapHK-1.0-release.apk.sha256` | — | 校驗碼 |

- 套件名：`com.wifi.openmap`
- versionCode / versionName：`1` / `1.0`
- minSdk 31（Android 12）、targetSdk 37
- 簽名：v2 簽章，憑證 `CN=OpenMap HK`，SHA-256 `9767d900073bbcf2c719e95a1cd70c65267e61db832a62b8bdce9b1f076d7f63`

```
e354c7680d38226a1f38bf455cc213d2be2db6a01e79032bf148adf5b81b925b  OpenMapHK-1.0-release.apk
```

## 安裝

```bash
adb install -r dist/OpenMapHK-1.0-release.apk
```

手機上直接開 APK 亦可（需允許「安裝未知來源應用程式」）。

如果之前裝過 debug 版，因為簽名不同必須先解除安裝：`adb uninstall com.wifi.openmap`（設定與快取會清空）。

## 已驗證（Release 版實機跑過）

- 2D 地形圖／航拍圖切換、繁中標籤
- 搜尋「clock tower」→ 鐘樓／前九廣鐵路鐘樓／尖沙咀鐘樓警察社區聯絡處
- 點「前往」→ 詳情：座標 22.275403, 114.170354、地段 GLA-HK 1210、附近 60 項
- 步行路線：1.69 公里、約 28 分鐘、60 段指示
- 3D 模式：航拍地球 + 3D Tiles 建築（三維模型開關正常）

## 簽名金鑰

`keystore/openmap-release.jks`（alias `openmap`，RSA 4096，有效期 10000 天），密碼見 `keystore.properties`。

這兩個檔案已被 `.gitignore` 排除，**請務必自行備份**：遺失後就無法對已發佈的 App 推送更新，只能換套件名重新上架。

## 版本升級步驟

1. 改 `app/build.gradle.kts` 的 `versionCode`（+1）與 `versionName`
2. `./gradlew :app:assembleRelease`
3. 更新 `dist/` 內的 APK 與 SHA-256