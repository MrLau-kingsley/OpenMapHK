package com.wifi.openmap.core

import android.content.Context

/** 簡單偏好設定（語言、底圖、首次使用提示）。 */
class Settings(context: Context) {

    private val prefs = context.getSharedPreferences("openmap_settings", Context.MODE_PRIVATE)

    /** "zh" 或 "en"。 */
    var language: String
        get() = prefs.getString("language", "zh") ?: "zh"
        set(value) = prefs.edit().putString("language", value).apply()

    /** "topo" 地形圖 / "imagery" 航拍圖。 */
    var basemap: String
        get() = prefs.getString("basemap", "topo") ?: "topo"
        set(value) = prefs.edit().putString("basemap", value).apply()

    var labelsVisible: Boolean
        get() = prefs.getBoolean("labels", true)
        set(value) = prefs.edit().putBoolean("labels", value).apply()
}