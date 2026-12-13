package com.wifi.openmap.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoMathTest {

    @Test
    fun distance_between_central_and_tsim_sha_tsui_is_about_2_5km() {
        val central = GeoPoint(22.2818, 114.1588)
        val tst = GeoPoint(22.2976, 114.1722)
        val meters = GeoMath.distanceMeters(central, tst)
        assertTrue("實際 $meters", meters in 1800.0..2600.0)
    }

    @Test
    fun distance_to_self_is_zero() {
        val p = GeoPoint(22.3193, 114.1694)
        assertEquals(0.0, GeoMath.distanceMeters(p, p), 0.0001)
    }

    @Test
    fun format_distance_switches_unit_at_one_km() {
        assertEquals("59 米", GeoMath.formatDistance(59.0))
        assertEquals("1.69 公里", GeoMath.formatDistance(1686.8))
    }

    @Test
    fun format_duration_handles_minutes_and_hours() {
        assertEquals("約 28 分鐘", GeoMath.formatDuration(1686.0))
        assertEquals("約 1 小時 15 分鐘", GeoMath.formatDuration(4500.0))
    }

    @Test
    fun local_frame_round_trips_within_a_few_metres() {
        val origin = GeoPoint(22.3193, 114.1694)
        val originHk = Hk80Point(835497.921, 820032.935)
        val frame = LocalHk80Frame(origin, originHk)

        val target = GeoPoint(22.3370, 114.1720)
        val back = frame.toWgs84(frame.toHk80(target))
        assertTrue(GeoMath.distanceMeters(target, back) < 3.0)
    }
}