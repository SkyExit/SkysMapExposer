package com.skystormer.skysmapexposer.integration.bmwebmarkers

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.skystormer.skysmapexposer.Config
import com.skystormer.skysmapexposer.Ui
import com.skystormer.skysmapexposer.bluemap.BlueMap
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID

/**
 * HTTP client for the BlueMap Web Markers (Marker Studio) server plugin (`/api/bm-editor/`).
 * Handles plugin detection, authentication (admin token, in-game plugin-channel token, or
 * whitelist username session), train line listing, and publishing waypoints/areas/stations.
 */
object BlueMapWebMarkersClient {

    data class SetInfo(val id: String, val label: String)

    data class PluginStatus(
        val version: String,
        val defaultMap: String,
        val maps: List<Pair<String, String>>,
        val defaultSets: Map<String, SetInfo>,
        val maxRegionArea: Long? = null,
        val capabilities: Set<String> = emptySet(),
    )

    data class TrainLineInfo(
        val id: String,
        val name: String,
        val color: String,
        val loop: Boolean,
        val stationCount: Int,
    )

    data class AuthSession(
        val token: String,
        val username: String,
        val defaultColor: String,
        val admin: Boolean,
    )

    enum class PublishType(val labelKey: String) {
        POI("skysmapexposer.integration.bmwm_type_poi"),
        AREA("skysmapexposer.integration.bmwm_type_area"),
        TRAIN_STATION("skysmapexposer.integration.bmwm_type_station"),
        ;

        val label: String get() = Ui.text(labelKey)
    }

    data class PublishRequest(
        val mapId: String,
        val type: PublishType,
        val name: String,
        val x: Double,
        val y: Double,
        val z: Double,
        val colorHex: String,
        val areaHalfSize: Int = 32,
        /** Optional explicit horizontal bounds: `[minX, minZ, maxX, maxZ]`. */
        val areaBounds: DoubleArray? = null,
        val trainLineIds: List<String> = emptyList(),
    )

    data class PublishResult(val ok: Boolean, val markerId: String?, val message: String)

    @Volatile
    private var cachedSession: AuthSession? = null

    @Volatile
    private var inGameSession: AuthSession? = null

    fun setInGameAuth(session: AuthSession?) {
        inGameSession = session
    }

    fun clearSessions() {
        cachedSession = null
        inGameSession = null
    }

    fun currentDefaultColor(): String? =
        inGameSession?.defaultColor ?: cachedSession?.defaultColor

    /** Probes `GET /api/bm-editor/status` on [blueMap]. Returns null if plugin is absent or unreachable. */
    fun probeStatus(blueMap: BlueMap): PluginStatus? = try {
        val reply = blueMap.getApi("api/bm-editor/status")
        if (reply.status != 200) null else parseStatus(reply.bodyText())
    } catch (_: Exception) {
        null
    }

    /** Parses the JSON body of `/api/bm-editor/status` (supports both v1.3.0 and extended integration block). */
    internal fun parseStatus(raw: String): PluginStatus? = try {
        val json = JsonParser.parseString(raw).asJsonObject
        if (json.has("ok") && json.get("ok").isJsonPrimitive && !json.get("ok").asBoolean) return null
        val version = json.get("version")?.takeIf { it.isJsonPrimitive }?.asString ?: return null
        val defaultMap = json.get("defaultMap")?.takeIf { it.isJsonPrimitive }?.asString ?: "world"
        val maps = json.getAsJsonArray("maps")?.mapNotNull { el ->
            val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val id = obj.get("id")?.asString ?: return@mapNotNull null
            val name = obj.get("name")?.asString ?: id
            id to name
        }.orEmpty()
        val sets = LinkedHashMap<String, SetInfo>()
        json.getAsJsonObject("defaultSets")?.entrySet()?.forEach { (key, el) ->
            val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val id = obj.get("id")?.asString ?: return@forEach
            val label = obj.get("label")?.asString ?: id
            sets[key] = SetInfo(id, label)
        }
        val integration = json.getAsJsonObject("integration")
        val maxArea = integration?.get("maxRegionArea")?.takeIf { it.isJsonPrimitive }?.asLong
        val caps = integration?.getAsJsonArray("capabilities")?.mapNotNull {
            it.takeIf { p -> p.isJsonPrimitive }?.asString
        }?.toSet().orEmpty()
        PluginStatus(version, defaultMap, maps, sets, maxArea, caps)
    } catch (_: Exception) {
        null
    }

    /** Returns HTTP auth headers using priority: admin token -> in-game channel token -> whitelist login. */
    private fun authHeaders(blueMap: BlueMap, username: String, forceRefresh: Boolean = false): Pair<List<Pair<String, String>>, String?> {
        val adminToken = Config.bmWebMarkersToken.trim()
        if (adminToken.isNotEmpty()) {
            return listOf("X-BM-Token" to adminToken) to null
        }
        if (!forceRefresh) {
            inGameSession?.let {
                if (it.username.equals(username, ignoreCase = true) || it.username.isBlank()) {
                    return listOf("Authorization" to "Bearer ${it.token}") to null
                }
            }
            cachedSession?.let {
                if (it.username.equals(username, ignoreCase = true)) {
                    return listOf("Authorization" to "Bearer ${it.token}") to null
                }
            }
        } else {
            cachedSession = null
        }
        return loginWithUsername(blueMap, username)
    }

    private fun loginWithUsername(blueMap: BlueMap, username: String): Pair<List<Pair<String, String>>, String?> {
        val body = JsonObject().apply { addProperty("username", username) }.toString()
        val reply = blueMap.postApi("api/bm-editor/login", body)
        val json = runCatching { JsonParser.parseString(reply.bodyText()).asJsonObject }.getOrNull()
        if (reply.status != 200 || json == null || json.get("ok")?.asBoolean != true) {
            val err = errorText(json, reply.status)
            return emptyList<Pair<String, String>>() to err
        }
        val token = json.get("session")?.asString ?: return emptyList<Pair<String, String>>() to errorText(json, reply.status)
        val role = json.get("role")?.asString
        val name = json.get("username")?.asString ?: username
        val color = json.get("defaultColor")?.takeIf { it.isJsonPrimitive }?.asString ?: "#3b82f6"
        val session = AuthSession(token, name, color, role == "admin")
        cachedSession = session
        return listOf("Authorization" to "Bearer $token") to null
    }

    /**
     * Fetches existing train lines for [mapId]. Uses the read-only public endpoint first when
     * available on newer plugin versions, then falls back to authenticated `/claims`.
     */
    fun fetchTrainLines(blueMap: BlueMap, mapId: String, username: String): List<TrainLineInfo> {
        val encodedMap = URLEncoder.encode(mapId, StandardCharsets.UTF_8)
        runCatching {
            val pub = blueMap.getApi("api/bm-editor/public/train?map=$encodedMap")
            if (pub.status == 200) {
                parseTrainLines(JsonParser.parseString(pub.bodyText()).asJsonObject)?.let { return it }
            }
        }
        val (headers, err) = authHeaders(blueMap, username)
        if (err != null) return emptyList()
        var reply = blueMap.getApi("api/bm-editor/claims?map=$encodedMap", headers)
        if (reply.status == 401 && Config.bmWebMarkersToken.isBlank()) {
            val (retryHeaders, retryErr) = authHeaders(blueMap, username, forceRefresh = true)
            if (retryErr != null) return emptyList()
            reply = blueMap.getApi("api/bm-editor/claims?map=$encodedMap", retryHeaders)
        }
        if (reply.status != 200) return emptyList()
        return runCatching {
            val root = JsonParser.parseString(reply.bodyText()).asJsonObject
            val train = root.getAsJsonObject("train") ?: return emptyList()
            parseTrainLines(train).orEmpty()
        }.getOrDefault(emptyList())
    }

    internal fun parseTrainLines(trainObj: JsonObject): List<TrainLineInfo>? {
        if (trainObj.has("ok") && trainObj.get("ok").isJsonPrimitive && !trainObj.get("ok").asBoolean) return null
        val arr = trainObj.getAsJsonArray("lines") ?: return null
        return arr.mapNotNull { el ->
            val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val id = obj.get("id")?.asString ?: return@mapNotNull null
            val name = obj.get("name")?.asString ?: id
            val color = obj.get("color")?.asString ?: "#3b82f6"
            val loop = obj.get("loop")?.takeIf { it.isJsonPrimitive }?.asBoolean == true
            val count = obj.getAsJsonArray("stations")?.size() ?: 0
            TrainLineInfo(id, name, color, loop, count)
        }
    }

    /** Publishes [req] as the player's own claim/station/area on the BlueMap server plugin. Blocking. */
    fun publish(blueMap: BlueMap, status: PluginStatus, username: String, req: PublishRequest): PublishResult {
        val payload = buildUpsertPayload(status, req, UUID.randomUUID()).toString()
        val (headers, authErr) = authHeaders(blueMap, username)
        if (authErr != null) return PublishResult(false, null, authErr)

        var reply = blueMap.postApi("api/bm-editor/upsert", payload, headers)
        if (reply.status == 401 && Config.bmWebMarkersToken.isBlank()) {
            val (retryHeaders, retryErr) = authHeaders(blueMap, username, forceRefresh = true)
            if (retryErr != null) return PublishResult(false, null, retryErr)
            reply = blueMap.postApi("api/bm-editor/upsert", payload, retryHeaders)
        }
        val json = runCatching { JsonParser.parseString(reply.bodyText()).asJsonObject }.getOrNull()
        if (reply.status == 200 && json != null && json.get("ok")?.asBoolean == true) {
            val markerId = json.get("markerId")?.takeIf { it.isJsonPrimitive }?.asString
            return PublishResult(true, markerId, Ui.text("skysmapexposer.integration.bmwm_published_ok", req.name))
        }
        return PublishResult(false, null, errorText(json, reply.status))
    }

    /** Builds the exact `/api/bm-editor/upsert` JSON payload expected by BlueMapWebMarkers. */
    internal fun buildUpsertPayload(status: PluginStatus, req: PublishRequest, requestId: UUID): JsonObject {
        val cleanColor = normaliseHex(req.colorHex)
        val hexNoHash = cleanColor.substring(1)
        val cleanName = req.name.trim().take(128)
        val root = JsonObject()
        root.addProperty("mapId", req.mapId)
        root.addProperty("requestId", requestId.toString())
        root.addProperty("color", cleanColor)

        val marker = JsonObject()
        marker.addProperty("label", cleanName)
        marker.addProperty("listed", true)
        marker.addProperty("minDistance", 0.0)
        marker.addProperty("maxDistance", 10_000_000.0)

        when (req.type) {
            PublishType.POI -> {
                root.addProperty("setId", status.defaultSets["poi"]?.id ?: "1")
                marker.addProperty("type", "poi")
                marker.add("position", pos3(req.x, req.y, req.z))
                marker.addProperty("icon", "api/bm-editor/poi-icon/$hexNoHash.svg")
                marker.add("anchor", JsonObject().apply { addProperty("x", 12); addProperty("y", 28) })
            }
            PublishType.AREA -> {
                root.addProperty("setId", status.defaultSets["shape"]?.id ?: "2")
                marker.addProperty("type", "shape")
                marker.addProperty("shapeY", Math.floor(req.y))
                val bounds = req.areaBounds
                val minX = bounds?.get(0) ?: (Math.floor(req.x) - req.areaHalfSize)
                val minZ = bounds?.get(1) ?: (Math.floor(req.z) - req.areaHalfSize)
                val maxX = bounds?.get(2) ?: (Math.floor(req.x) + req.areaHalfSize)
                val maxZ = bounds?.get(3) ?: (Math.floor(req.z) + req.areaHalfSize)
                val shape = JsonArray()
                shape.add(pos2(minX, minZ))
                shape.add(pos2(maxX, minZ))
                shape.add(pos2(maxX, maxZ))
                shape.add(pos2(minX, maxZ))
                marker.add("shape", shape)
                marker.addProperty("lineWidth", 2)
                marker.add("lineColor", rgbaJson(cleanColor, 1.0))
                marker.add("fillColor", rgbaJson(cleanColor, 0.35))
                marker.addProperty("depthTest", false)
            }
            PublishType.TRAIN_STATION -> {
                root.addProperty("setId", status.defaultSets["train"]?.id ?: "3")
                root.addProperty("kind", "station")
                val lines = JsonArray()
                req.trainLineIds.forEach(lines::add)
                root.add("trainLines", lines)
                marker.addProperty("type", "poi")
                marker.add("position", pos3(req.x, req.y, req.z))
                marker.addProperty("icon", "api/bm-editor/station-icon/none.svg")
                marker.add("anchor", JsonObject().apply { addProperty("x", 12); addProperty("y", 12) })
            }
        }
        root.add("marker", marker)
        return root
    }

    private fun pos2(x: Double, z: Double) = JsonObject().apply {
        addProperty("x", x)
        addProperty("z", z)
    }

    private fun pos3(x: Double, y: Double, z: Double) = JsonObject().apply {
        addProperty("x", x)
        addProperty("y", y)
        addProperty("z", z)
    }

    private fun rgbaJson(hex: String, alpha: Double): JsonObject {
        val rgb = hex.substring(1).toInt(16)
        return JsonObject().apply {
            addProperty("r", (rgb shr 16) and 0xFF)
            addProperty("g", (rgb shr 8) and 0xFF)
            addProperty("b", rgb and 0xFF)
            addProperty("a", alpha)
        }
    }

    private fun normaliseHex(raw: String): String {
        val cleaned = raw.trim().removePrefix("#").lowercase(Locale.ROOT)
        return if (cleaned.matches(Regex("[0-9a-f]{6}"))) "#$cleaned" else "#3b82f6"
    }

    private fun errorText(json: JsonObject?, httpStatus: Int): String {
        val msg = json?.get("error")?.takeIf { it.isJsonPrimitive }?.asString
        return if (!msg.isNullOrBlank()) msg else Ui.text("skysmapexposer.integration.bmwm_http_error", httpStatus)
    }
}
