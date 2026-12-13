package com.wifi.openmap.feature.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.wifi.openmap.core.GeoPoint
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

@Composable
fun MapCanvas(
    modifier: Modifier = Modifier,
    styleJson: String,
    onMapReady: (MapLibreMap, Style) -> Unit,
    onTap: (GeoPoint) -> Unit,
    onCameraIdle: (GeoPoint, Double) -> Unit,
) {
    val context = LocalContext.current
    var mapView by remember { mutableStateOf<MapView?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            MapView(ctx).apply {
                onCreate(null)
                onStart()
                onResume()
                mapView = this
                getMapAsync { map ->
                    map.uiSettings.isAttributionEnabled = false
                    map.uiSettings.isLogoEnabled = false
                    map.uiSettings.isCompassEnabled = false
                    map.uiSettings.isRotateGesturesEnabled = true
                    map.uiSettings.isTiltGesturesEnabled = true
                    map.setMaxZoomPreference(20.0)
                    map.setStyle(Style.Builder().fromJson(styleJson)) { style ->
                        onMapReady(map, style)
                    }
                    map.addOnMapClickListener { latLng ->
                        onTap(GeoPoint(latLng.latitude, latLng.longitude))
                        true
                    }
                    map.addOnCameraIdleListener {
                        val position = map.cameraPosition
                        val target = position.target
                        if (target != null) {
                            onCameraIdle(GeoPoint(target.latitude, target.longitude), position.zoom)
                        }
                    }
                }
            }
        },
    )

    DisposableEffect(Unit) {
        onDispose {
            mapView?.let { view ->
                view.onPause()
                view.onStop()
                view.onDestroy()
            }
            mapView = null
        }
    }
}

// ------------------------------------------------------------------ 圖層工具

fun Style.setPoint(sourceId: String, point: GeoPoint?) {
    val features = if (point == null) emptyArray() else arrayOf(
        Feature.fromGeometry(Point.fromLngLat(point.lng, point.lat))
    )
    getSourceAs<GeoJsonSource>(sourceId)?.setGeoJson(FeatureCollection.fromFeatures(features))
}

fun Style.setLine(sourceId: String, points: List<GeoPoint>) {
    val geoJson = if (points.size < 2) {
        FeatureCollection.fromFeatures(emptyArray())
    } else {
        FeatureCollection.fromFeature(
            Feature.fromGeometry(
                LineString.fromLngLats(points.map { Point.fromLngLat(it.lng, it.lat) })
            )
        )
    }
    getSourceAs<GeoJsonSource>(sourceId)?.setGeoJson(geoJson)
}

fun Style.setVisibility(layerId: String, visible: Boolean) {
    getLayer(layerId)?.setProperties(
        PropertyFactory.visibility(if (visible) "visible" else "none")
    )
}

fun MapLibreMap.moveTo(point: GeoPoint, zoom: Double = 17.0) {
    animateCamera(
        CameraUpdateFactory.newLatLngZoom(LatLng(point.lat, point.lng), zoom),
        900,
    )
}

fun MapLibreMap.fitPoints(points: List<GeoPoint>, paddingPx: Int = 120) {
    if (points.size < 2) return
    val builder = LatLngBounds.Builder()
    points.forEach { builder.include(LatLng(it.lat, it.lng)) }
    runCatching {
        animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), paddingPx), 900)
    }
}