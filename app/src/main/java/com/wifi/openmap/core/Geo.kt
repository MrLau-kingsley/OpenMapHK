package com.wifi.openmap.core

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** WGS84 經緯度。 */
data class GeoPoint(val lat: Double, val lng: Double)

/** 香港 1980 方格網坐標（米）。 */
data class Hk80Point(val e: Double, val n: Double)

object GeoMath {

    private const val EARTH_RADIUS = 6371008.8

    /** 兩點間大圓距離（米）。 */
    fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLng / 2).pow(2)
        return 2 * EARTH_RADIUS * asin(min(1.0, sqrt(h)))
    }

    fun formatDistance(meters: Double): String =
        if (meters < 1000) "${meters.roundToInt()} 米"
        else String.format("%.2f 公里", meters / 1000)

    fun formatDuration(seconds: Double): String {
        val mins = (seconds / 60).roundToInt()
        return if (mins < 60) "約 $mins 分鐘" else "約 ${mins / 60} 小時 ${mins % 60} 分鐘"
    }
}

/**
 * 以一個已知的 WGS84 ↔ HK80 對應點做局部線性換算。
 * 香港範圍內（數十公里）誤差約數米，足以用於顯示附近設施位置；
 * 需要精確定位時仍然會呼叫地政總署的轉換 API。
 */
class LocalHk80Frame(val origin: GeoPoint, val originHk: Hk80Point) {

    private val metersPerDegLat = 111132.0
    private val metersPerDegLng = 111320.0 * cos(Math.toRadians(origin.lat))

    fun toWgs84(hk: Hk80Point): GeoPoint = GeoPoint(
        lat = origin.lat + (hk.n - originHk.n) / metersPerDegLat,
        lng = origin.lng + (hk.e - originHk.e) / metersPerDegLng,
    )

    fun toHk80(point: GeoPoint): Hk80Point = Hk80Point(
        e = originHk.e + (point.lng - origin.lng) * metersPerDegLng,
        n = originHk.n + (point.lat - origin.lat) * metersPerDegLat,
    )
}