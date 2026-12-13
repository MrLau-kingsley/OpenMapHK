package com.wifi.openmap.feature.map

import com.wifi.openmap.core.HkApi
import org.json.JSONArray
import org.json.JSONObject

/**
 * 用 JSON 直接建 MapLibre style：
 * 底圖、影像圖、標籤、路線、標記全部一次過定義，避免逐個 layer 呼叫 API。
 */
object MapStyles {

    const val ID_TOPO = "layer-topo"
    const val ID_IMAGERY = "layer-imagery"
    const val ID_LABEL = "layer-label"
    const val ID_PIN = "layer-pin"
    const val ID_PIN_HALO = "layer-pin-halo"
    const val ID_ME = "layer-me"
    const val ID_ROUTE = "layer-route"
    const val ID_ROUTE_HALO = "layer-route-halo"

    private const val TILES = HkApi.BASE_TILES

    fun build(basemap: String, labels: Boolean): String {
        val root = JSONObject()
        root.put("version", 8)
        root.put("name", "HK OpenMap")
        root.put("sources", sources())
        root.put("layers", layers(basemap, labels))
        return root.toString()
    }

    private fun sources(): JSONObject {
        val sources = JSONObject()
        sources.put(
            "topo",
            raster(
                tileUrl = "$TILES/gs/api/v1.0.0/xyz/basemap/WGS84/{z}/{x}/{y}.png",
                minZoom = 10,
                maxZoom = 20,
                attribution = "Map from Lands Department",
            )
        )
        sources.put(
            "imagery",
            raster(
                tileUrl = "$TILES/gs/api/v1.0.0/xyz/imagery/WGS84/{z}/{x}/{y}.png",
                minZoom = 0,
                maxZoom = 20,
                attribution = "Aerial Photograph from Lands Department",
            )
        )
        sources.put(
            "labels",
            raster(
                tileUrl = "$TILES/gs/api/v1.0.0/xyz/label/hk/tc/WGS84/{z}/{x}/{y}.png",
                minZoom = 10,
                maxZoom = 20,
                attribution = "Map from Lands Department",
            )
        )
        sources.put("pins", emptyGeoJson())
        sources.put("me", emptyGeoJson())
        sources.put("route", emptyGeoJson())
        return sources
    }

    private fun raster(tileUrl: String, minZoom: Int, maxZoom: Int, attribution: String): JSONObject =
        JSONObject().apply {
            put("type", "raster")
            put("tiles", JSONArray().put(tileUrl))
            put("tileSize", 256)
            put("minzoom", minZoom)
            put("maxzoom", maxZoom)
            put("attribution", attribution)
        }

    private fun emptyGeoJson(): JSONObject = JSONObject().apply {
        put("type", "geojson")
        put("data", JSONObject().put("type", "FeatureCollection").put("features", JSONArray()))
    }

    private fun layers(basemap: String, labels: Boolean): JSONArray {
        val layers = JSONArray()
        layers.put(
            JSONObject().apply {
                put("id", "background")
                put("type", "background")
                put("paint", JSONObject().put("background-color", "#E9EFF4"))
            }
        )
        layers.put(
            rasterLayer(ID_IMAGERY, "imagery", visible = basemap == "imagery")
        )
        layers.put(
            rasterLayer(ID_TOPO, "topo", visible = basemap != "imagery")
        )
        layers.put(
            rasterLayer(ID_LABEL, "labels", visible = labels)
        )
        layers.put(
            lineLayer(
                id = ID_ROUTE_HALO,
                source = "route",
                color = "#FFFFFF",
                width = 11.0,
                opacity = 0.85,
            )
        )
        layers.put(
            lineLayer(id = ID_ROUTE, source = "route", color = "#1565C0", width = 5.0, opacity = 1.0)
        )
        layers.put(
            circleLayer(
                id = ID_ME,
                source = "me",
                radius = 7,
                color = "#1E88E5",
                strokeColor = "#FFFFFF",
                strokeWidth = 2.5,
                opacity = 1.0,
            )
        )
        layers.put(
            circleLayer(
                id = ID_PIN_HALO,
                source = "pins",
                radius = 13,
                color = "#FFFFFF",
                strokeColor = "#FFFFFF",
                strokeWidth = 0.0,
                opacity = 0.85,
            )
        )
        layers.put(
            circleLayer(
                id = ID_PIN,
                source = "pins",
                radius = 7,
                color = "#D32F2F",
                strokeColor = "#FFFFFF",
                strokeWidth = 1.5,
                opacity = 1.0,
            )
        )
        return layers
    }

    private fun rasterLayer(id: String, source: String, visible: Boolean): JSONObject =
        JSONObject().apply {
            put("id", id)
            put("type", "raster")
            put("source", source)
            put("layout", JSONObject().put("visibility", if (visible) "visible" else "none"))
            put("paint", JSONObject().put("raster-fade-duration", 100))
        }

    private fun lineLayer(
        id: String,
        source: String,
        color: String,
        width: Double,
        opacity: Double,
    ): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", "line")
        put("source", source)
        put("layout", JSONObject().put("line-cap", "round").put("line-join", "round"))
        put(
            "paint", JSONObject()
                .put("line-color", color)
                .put("line-width", width)
                .put("line-opacity", opacity)
        )
    }

    private fun circleLayer(
        id: String,
        source: String,
        radius: Int,
        color: String,
        strokeColor: String,
        strokeWidth: Double,
        opacity: Double,
    ): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", "circle")
        put("source", source)
        put(
            "paint", JSONObject()
                .put("circle-radius", radius)
                .put("circle-color", color)
                .put("circle-opacity", opacity)
                .put("circle-stroke-color", strokeColor)
                .put("circle-stroke-width", strokeWidth)
        )
    }
}