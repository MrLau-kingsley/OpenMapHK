package com.wifi.openmap.core

/** 搜尋結果／地圖上的一個地點。 */
data class Place(
    val nameZh: String,
    val nameEn: String,
    val addressZh: String,
    val addressEn: String,
    val districtZh: String,
    val hk80: Hk80Point,
    val latLng: GeoPoint? = null,
) {
    val displayName: String get() = nameZh.ifBlank { nameEn }
    val displayAddress: String get() = addressZh.ifBlank { addressEn }
}

/** Identify API 內的一項設施。 */
data class FacilityItem(
    val category: String,
    val name: String,
    val address: String,
    val details: List<Pair<String, String>>,
)

/** Identify API 內的一幢建築物／一個地址。 */
data class BuildingBlock(
    val name: String,
    val address: String,
    val facilities: List<FacilityItem>,
)

/** 點選地圖後的完整地點資訊。 */
data class PlaceDetail(
    val title: String,
    val subtitle: String,
    val blocks: List<BuildingBlock>,
    val lots: List<String>,
) {
    val facilityCount: Int get() = blocks.sumOf { it.facilities.size }
}

/** 1 公里內的設施。 */
data class NearbyItem(
    val name: String,
    val address: String,
    val category: String,
    val hk80: Hk80Point,
    val latLng: GeoPoint? = null,
    val distanceMeters: Double = 0.0,
)

/** 步行路線。 */
data class RoutePlan(
    val distanceMeters: Double,
    val durationSeconds: Double,
    val points: List<GeoPoint>,
    val steps: List<String>,
)