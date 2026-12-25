package com.skystormer.skysmapexposer.integration

import com.skystormer.skysmapexposer.Config
import com.skystormer.skysmapexposer.integration.bmwebmarkers.BlueMapWebMarkersClient
import com.skystormer.skysmapexposer.integration.bmwebmarkers.BlueMapWebMarkersClient.PublishRequest
import com.skystormer.skysmapexposer.integration.bmwebmarkers.BlueMapWebMarkersClient.PublishType
import com.skystormer.skysmapexposer.integration.bmwebmarkers.BlueMapWebMarkersIcons
import com.skystormer.skysmapexposer.pins.MarkerFilter
import com.skystormer.skysmapexposer.pins.Markers
import com.skystormer.skysmapexposer.pins.PolygonTriangulator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class BlueMapWebMarkersTest {

    private val sampleStatusJson = """
        {
          "ok": true,
          "version": "1.3.0",
          "defaultMap": "world",
          "maps": [{"id": "world", "name": "Overworld"}],
          "defaultSets": {
            "poi": {"id": "1", "label": "SPAWN"},
            "shape": {"id": "2", "label": "Bases"},
            "train": {"id": "3", "label": "Train"}
          },
          "integration": {
            "maxRegionArea": 12000000,
            "capabilities": ["public-train", "channel-auth"]
          }
        }
    """.trimIndent()

    @Test
    fun `parses status json including optional integration metadata`() {
        val status = BlueMapWebMarkersClient.parseStatus(sampleStatusJson)
        assertNotNull(status)
        status!!
        assertEquals("1.3.0", status.version)
        assertEquals("world", status.defaultMap)
        assertEquals("3", status.defaultSets["train"]?.id)
        assertEquals(12_000_000L, status.maxRegionArea)
        assertTrue("public-train" in status.capabilities)
    }

    @Test
    fun `builds upsert payloads for poi, area, and train station`() {
        val status = BlueMapWebMarkersClient.parseStatus(sampleStatusJson)!!
        val reqId = UUID.fromString("00000000-0000-0000-0000-000000000042")

        val poi = BlueMapWebMarkersClient.buildUpsertPayload(
            status,
            PublishRequest("world", PublishType.POI, "Home", 10.5, 64.0, -20.5, "#ff5500"),
            reqId,
        )
        assertEquals("1", poi.get("setId").asString)
        assertEquals("api/bm-editor/poi-icon/ff5500.svg", poi.getAsJsonObject("marker").get("icon").asString)

        val area = BlueMapWebMarkersClient.buildUpsertPayload(
            status,
            PublishRequest("world", PublishType.AREA, "Base", 100.0, 70.0, 200.0, "#00aa88", areaHalfSize = 50),
            reqId,
        )
        assertEquals("2", area.get("setId").asString)
        assertEquals("shape", area.getAsJsonObject("marker").get("type").asString)
        assertEquals(4, area.getAsJsonObject("marker").getAsJsonArray("shape").size())

        val station = BlueMapWebMarkersClient.buildUpsertPayload(
            status,
            PublishRequest("world", PublishType.TRAIN_STATION, "Hbf", 0.0, 50.0, 0.0, "#112233", trainLineIds = listOf("line-u1")),
            reqId,
        )
        assertEquals("3", station.get("setId").asString)
        assertEquals("station", station.get("kind").asString)
        assertEquals("line-u1", station.getAsJsonArray("trainLines")[0].asString)
    }

    @Test
    fun `renders procedural icons for poi and single or interchange stations`() {
        assertTrue(BlueMapWebMarkersIcons.isPoiIcon("api/bm-editor/poi-icon/3b82f6.svg"))
        assertTrue(BlueMapWebMarkersIcons.isStationIcon("api/bm-editor/station-icon/none.svg"))
        assertTrue(BlueMapWebMarkersIcons.isStationIcon("api/bm-editor/station-icon/ff0000-00ff00-0000ff.svg"))
        assertEquals(0x3B82F6, BlueMapWebMarkersIcons.primaryRgb("api/bm-editor/poi-icon/3b82f6.svg"))
        assertNull(BlueMapWebMarkersIcons.primaryRgb("api/bm-editor/station-icon/none.svg"))

        val poi = BlueMapWebMarkersIcons.renderArgb("api/bm-editor/poi-icon/3b82f6.svg")!!
        assertEquals(24, poi.first)
        assertEquals(24 * 28, poi.second.size)
        assertTrue(poi.second.any { (it ushr 24) > 200 })

        val none = BlueMapWebMarkersIcons.renderArgb("api/bm-editor/station-icon/none.svg")!!
        assertEquals(24, none.first)
        assertEquals(24 * 24, none.second.size)

        val single = BlueMapWebMarkersIcons.renderArgb("api/bm-editor/station-icon/e11d48.svg")!!
        assertEquals(24, single.first)
        assertTrue(single.second.any { (it and 0xFFFFFF) == 0xE11D48 })

        val multi = BlueMapWebMarkersIcons.renderArgb("api/bm-editor/station-icon/ff0000-00ff00-0000ff.svg")!!
        assertTrue(multi.first > 24)
        assertTrue(multi.second.size / multi.first >= 22)
    }

    @Test
    fun `triangulates convex and concave polygons safely`() {
        val square = floatArrayOf(0f, 0f, 10f, 0f, 10f, 10f, 0f, 10f)
        val sqTris = PolygonTriangulator.triangulate(square)
        assertEquals(6, sqTris.size)
        val (cx, cz) = PolygonTriangulator.centroid(square)
        assertEquals(5.0, cx, 1e-6)
        assertEquals(5.0, cz, 1e-6)

        // Concave L-shape (6 vertices -> 4 triangles -> 12 indices)
        val lShape = floatArrayOf(0f, 0f, 10f, 0f, 10f, 4f, 4f, 4f, 4f, 10f, 0f, 10f)
        val lTris = PolygonTriangulator.triangulate(lShape)
        assertEquals(12, lTris.size)

        // Reverse winding gives same triangle count
        val lShapeCw = floatArrayOf(0f, 10f, 4f, 10f, 4f, 4f, 10f, 4f, 10f, 0f, 0f, 0f)
        assertEquals(12, PolygonTriangulator.triangulate(lShapeCw).size)

        // Degenerate polygon returns empty
        assertEquals(0, PolygonTriangulator.triangulate(floatArrayOf(0f, 0f, 5f, 0f)).size)
    }

    @Test
    fun `marker filter separates trains, areas, and preserves world border`() {
        val border = Markers.Outline("World Border", floatArrayOf(-10f, -10f, 10f, -10f, 10f, 10f), true, 0xFFFF0000.toInt(), 2f, kind = Markers.OutlineKind.BORDER_OR_OTHER)
        val area = Markers.Outline("My Base", floatArrayOf(0f, 0f, 10f, 0f, 10f, 10f), true, 0xFF00AAFF.toInt(), 2f, kind = Markers.OutlineKind.AREA)
        val train = Markers.Outline("U8", floatArrayOf(0f, 0f, 50f, 0f), false, 0xFF00FF00.toInt(), 4f, id = "train-track-u8", kind = Markers.OutlineKind.TRAIN_LINE)
        val station = Markers.Point("Train", "Hbf", "", 0.0, 64.0, 0.0, "api/bm-editor/station-icon/00ff00.svg", setId = "3")

        assertEquals(MarkerFilter.Kind.TRAIN, MarkerFilter.kindOf(station))
        assertEquals(MarkerFilter.Kind.AREA, MarkerFilter.itemOf(area, Config.OVERWORLD)?.kind)
        assertEquals(MarkerFilter.Kind.TRAIN, MarkerFilter.itemOf(train, Config.OVERWORLD)?.kind)
        assertNull(MarkerFilter.itemOf(border, Config.OVERWORLD))

        try {
            MarkerFilter.rules = MarkerFilter.Rules(kinds = setOf(MarkerFilter.Kind.TRAIN))
            val kept = MarkerFilter.filterOutlines(listOf(border, area, train), Config.OVERWORLD)
            assertEquals(listOf("World Border", "U8"), kept.map { it.label })

            MarkerFilter.rules = MarkerFilter.Rules(kinds = setOf(MarkerFilter.Kind.AREA))
            val keptAreas = MarkerFilter.filterOutlines(listOf(border, area, train), Config.OVERWORLD)
            assertEquals(listOf("World Border", "My Base"), keptAreas.map { it.label })
        } finally {
            MarkerFilter.forget()
        }
    }
}
