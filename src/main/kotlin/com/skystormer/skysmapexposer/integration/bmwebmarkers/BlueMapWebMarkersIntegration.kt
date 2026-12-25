package com.skystormer.skysmapexposer.integration.bmwebmarkers

import com.skystormer.skysmapexposer.Config
import com.skystormer.skysmapexposer.MapExposerClient
import com.skystormer.skysmapexposer.MapMods
import com.skystormer.skysmapexposer.Session
import com.skystormer.skysmapexposer.Ui
import com.skystormer.skysmapexposer.integration.IntegrationKind
import com.skystormer.skysmapexposer.integration.IntegrationSettingsUi
import com.skystormer.skysmapexposer.integration.MapExposerIntegration
import com.skystormer.skysmapexposer.pins.Markers

/**
 * Integration with the BlueMap Web Markers (Marker Studio) server plugin.
 *
 * Detects the plugin via `GET /api/bm-editor/status` (or passively from its markers/icons),
 * enhances rendering of areas (filled polygons) and U-Bahn/train lines (dark casing + Stuttgart
 * interchange icons), adds dedicated `Trains` and `Areas` filter chips, and lets players publish
 * waypoints or map locations directly under their own name.
 */
object BlueMapWebMarkersIntegration : MapExposerIntegration {
    override val id = "bluemap_web_markers"
    override val displayName: String get() = Ui.text("skysmapexposer.integration.bmwm_name")
    override val description: String get() = Ui.text("skysmapexposer.integration.bmwm_desc")
    override val kind = IntegrationKind.SERVER_PLUGIN
    override val url = "https://github.com/SkyExit/Bluemap-Marker-Plugin-Web"
    override val hasSettings = true

    @Volatile
    var status: BlueMapWebMarkersClient.PluginStatus? = null
        private set

    @Volatile
    private var detectedFromMarkers = false

    @Volatile
    private var checking = false

    override fun isDetected(): Boolean = status != null || detectedFromMarkers

    /** Whether [setId]/[setLabel] corresponds to the plugin's Train/U-Bahn marker set. */
    fun isTrainSet(setId: String, setLabel: String): Boolean {
        val known = status?.defaultSets?.get("train")
        if (known != null && setId == known.id) return true
        val lower = setLabel.trim().lowercase()
        return lower == "train" || lower == "trains" || lower == "u-bahn" || lower == "ubahn" || lower == "transit" || lower == "metro"
    }

    /** Passive detection when markers contain BlueMapWebMarkers icons or train tracks. */
    fun noteMarkers(points: List<Markers.Point>, outlines: List<Markers.Outline>) {
        if (detectedFromMarkers) return
        val hasBmwm = points.any {
            BlueMapWebMarkersIcons.isStationIcon(it.icon) || BlueMapWebMarkersIcons.isPoiIcon(it.icon)
        } || outlines.any { it.kind == Markers.OutlineKind.TRAIN_LINE }
        if (hasBmwm) detectedFromMarkers = true
    }

    /** Whether waypoints/locations in [dimension] can currently be published to the server plugin. */
    fun canPublish(dimension: String?): Boolean {
        if (!Config.bmWebMarkersEnabled || !Config.bmWebMarkersPublish) return false
        val session = Session.current ?: return false
        return status != null && dimension != null && session.server.markersFor(dimension) != null
    }

    override fun statusLine(): String {
        val current = status
        return when {
            checking -> Ui.text("skysmapexposer.integration.bmwm_checking")
            current != null -> Ui.text("skysmapexposer.integration.bmwm_detected", current.version)
            detectedFromMarkers -> Ui.text("skysmapexposer.integration.bmwm_detected_markers")
            Session.current == null -> Ui.text("skysmapexposer.integration.bmwm_no_bluemap")
            else -> Ui.text("skysmapexposer.integration.bmwm_not_detected")
        }
    }

    override fun onInit() {
        BlueMapWebMarkersChannel.register()
    }

    override fun onSessionStart(session: Session) {
        status = null
        detectedFromMarkers = false
        probe(session)
    }

    override fun onLeave() {
        status = null
        detectedFromMarkers = false
        checking = false
        BlueMapWebMarkersClient.clearSessions()
    }

    override fun onSettingsSaved() {
        // Admin token might have changed: clear cached sessions so next request re-auths cleanly.
        if (Config.bmWebMarkersToken.isNotBlank()) {
            BlueMapWebMarkersClient.clearSessions()
        }
    }

    fun probe(session: Session) {
        if (checking) return
        checking = true
        session.work {
            try {
                val found = BlueMapWebMarkersClient.probeStatus(session.blueMap)
                if (Session.current === session) {
                    status = found
                }
            } finally {
                if (Session.current === session) checking = false
            }
        }
    }

    override fun buildSettings(ui: IntegrationSettingsUi) {
        val enabled = ui.configToggle(
            "skysmapexposer.integration.bmwm_enabled",
            "skysmapexposer.integration.bmwm_enabled_tip",
            "bmWebMarkersEnabled",
        )
        val areas = ui.configToggle(
            "skysmapexposer.integration.bmwm_show_areas",
            "skysmapexposer.integration.bmwm_show_areas_tip",
            "bmWebMarkersShowAreas",
            ui.on(enabled),
        )
        ui.configSlider(
            "skysmapexposer.integration.bmwm_area_opacity",
            "skysmapexposer.integration.bmwm_area_opacity_tip",
            "bmWebMarkersAreaFillOpacity",
            0,
            100,
            ui.on(enabled, areas),
        ) { Ui.text("skysmapexposer.settings.percent", it) }
        val trains = ui.configToggle(
            "skysmapexposer.integration.bmwm_show_trains",
            "skysmapexposer.integration.bmwm_show_trains_tip",
            "bmWebMarkersShowTrains",
            ui.on(enabled),
        )
        ui.configToggle(
            "skysmapexposer.integration.bmwm_enhanced_trains",
            "skysmapexposer.integration.bmwm_enhanced_trains_tip",
            "bmWebMarkersEnhancedTrains",
            ui.on(enabled, trains),
        )
        val publish = ui.configToggle(
            "skysmapexposer.integration.bmwm_publish",
            "skysmapexposer.integration.bmwm_publish_tip",
            "bmWebMarkersPublish",
            ui.on(enabled),
        )
        ui.configString(
            "skysmapexposer.integration.bmwm_admin_token",
            "skysmapexposer.integration.bmwm_admin_token_tip",
            "bmWebMarkersToken",
            ui.on(enabled, publish),
        )
        ui.buttonKey(
            "skysmapexposer.integration.bmwm_publish_waypoint",
            text = { Ui.text("skysmapexposer.integration.bmwm_publish_open") },
            tip = { Ui.text("skysmapexposer.integration.bmwm_publish_waypoint_tip") },
            active = {
                canPublish(MapMods.shownDimension() ?: MapExposerClient.here()) &&
                    MapMods.adapter?.myWaypoints() != null
            },
        ) {
            val dim = MapMods.shownDimension() ?: MapExposerClient.here() ?: return@buttonKey
            val (actualDim, mine) = MapMods.adapter?.myWaypoints(dim) ?: return@buttonKey
            Ui.open(WaypointPublishPickerScreen(ui.currentScreen(), actualDim, mine))
        }
        ui.buttonKey(
            "skysmapexposer.integration.bmwm_recheck",
            text = { Ui.text("skysmapexposer.integration.bmwm_recheck_btn") },
            tip = { Ui.text("skysmapexposer.integration.bmwm_recheck_tip") },
            active = { Session.current != null && !checking },
        ) {
            val session = Session.current ?: return@buttonKey
            probe(session)
            val dim = MapMods.shownDimension() ?: MapExposerClient.here()
            dim?.let(session.server::markersFor)?.let(session.markers::refreshNow)
        }
    }
}
