package com.wifi.openmap.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 地政總署 API 回應解析測試（用真實回應樣本）。
 */
class HkApiParseTest {

    @Test
    fun parseSearch_maps_fields_and_skips_invalid_points() {
        val body = """
        [
          {"addressZH":"","nameZH":"鐘樓","districtZH":"灣仔區","x":835596.0,"y":815172.0,
           "nameEN":"Clock Tower","addressEN":"","districtEN":"Wan Chai District"},
          {"addressZH":"","nameZH":"座標殘缺","districtZH":"","x":0,"y":0,
           "nameEN":"Broken","addressEN":"","districtEN":""}
        ]
        """.trimIndent()

        val places = parseSearch(body)
        assertEquals(1, places.size)
        assertEquals("鐘樓", places[0].nameZh)
        assertEquals(835596.0, places[0].hk80.e, 0.001)
        assertEquals(815172.0, places[0].hk80.n, 0.001)
    }

    @Test
    fun parseIdentify_reads_title_address_facilities_and_lot() {
        val body = """
        {"results":[
          {"type":"ADDRESS","cheader":"建築物資訊","addressInfo":[
            {"cname":"尖沙咀鐘樓","caddress":"九龍尖沙咀天星碼頭","baseLevel":0,"roofLevel":3,
             "facility":[
               {"cheader":"公共設施","addressInfo":[
                 {"cname":"洗手間","caddress":"地下",
                  "cextrainfo":{"開放時間":"06:00 - 24:00","電話":null}}
               ]}
             ]}
          ]},
          {"type":"LOT","addressInfo":[{"LOT_FULLNAME":"GLA-HK 1210"}]}
        ]}
        """.trimIndent()

        val detail = parseIdentify(body)
        assertEquals("尖沙咀鐘樓", detail.title)
        assertEquals("九龍尖沙咀天星碼頭", detail.subtitle)
        assertEquals(listOf("GLA-HK 1210"), detail.lots)
        assertEquals(1, detail.blocks.size)

        val facility = detail.blocks[0].facilities.single()
        assertEquals("公共設施", facility.category)
        assertEquals("洗手間", facility.name)
        assertTrue(facility.details.any { it.first == "開放時間" && it.second == "06:00 - 24:00" })
        // JSON null 不應變成 "null" 字串
        assertTrue(facility.details.none { it.second == "null" })
    }

    @Test
    fun parseIdentify_falls_back_to_lot_when_no_address() {
        val body = """{"results":[{"type":"LOT","addressInfo":[{"LOT_FULLNAME":"IL 8797"}]}]}"""
        val detail = parseIdentify(body)
        assertEquals("IL 8797", detail.title)
    }

    @Test
    fun parseNearby_strips_html_and_builds_category() {
        val body = """
        [{"name":"蘭杜街","address":"","x":835600.0,"y":816200.0,
          "additionalInfoKey":["不收費用的泊車位數目"],
          "additionalInfoValue":["電單車: 25<br/>貨車: 2<br/>"]}]
        """.trimIndent()

        val items = parseNearby(body)
        assertEquals(1, items.size)
        assertEquals("蘭杜街", items[0].name)
        assertEquals("不收費用的泊車位數目：電單車: 25 貨車: 2", items[0].category)
    }

    @Test
    fun parsePedestrianRoute_reads_length_time_and_steps() {
        val body = """
        {"routes":{"features":[{"attributes":{"Total_Length":1686.8287,"Total_Time":28.1138},
          "geometry":{"paths":[[[114.1588,22.2818,0],[114.1703,22.2754,0]]]}}]},
         "directions":[{"summary":{"totalLength":1686.8287,"totalTime":28.1138},
          "features":[
            {"attributes":{"text":"從 起點 出發"}},
            {"attributes":{"text":"向前沿 遮打道 行走"}}
          ]}]}
        """.trimIndent()

        val plan = parsePedestrianRoute(body)
        assertNotNull(plan)
        requireNotNull(plan)
        assertEquals(1686.83, plan.distanceMeters, 0.01)
        assertEquals(28.1138 * 60, plan.durationSeconds, 0.5)
        assertEquals(2, plan.points.size)
        assertEquals(22.2818, plan.points[0].lat, 0.0001)
        assertEquals(listOf("從 起點 出發", "向前沿 遮打道 行走"), plan.steps)
    }
}