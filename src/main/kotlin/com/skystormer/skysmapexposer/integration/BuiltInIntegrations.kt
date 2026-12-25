package com.skystormer.skysmapexposer.integration

import com.skystormer.skysmapexposer.Config
import com.skystormer.skysmapexposer.MapMods
import com.skystormer.skysmapexposer.Ui
import com.skystormer.skysmapexposer.pins.MapSyncPlayers
import com.skystormer.skysmapexposer.serverdata.ServerData
import com.skystormer.skysmapexposer.terrain.FillTarget
import net.fabricmc.loader.api.FabricLoader

/** Voxy Server Side / LOD Server Support (client mod or server plugin). */
object VssIntegration : MapExposerIntegration {
    override val id = "vss"
    override val displayName: String get() = Ui.text("skysmapexposer.integration.vss_name")
    override val description: String get() = Ui.text("skysmapexposer.integration.vss_desc")
    override val kind = IntegrationKind.CLIENT_AND_SERVER
    override val hasSettings = true

    override fun isDetected(): Boolean = MapMods.landMod || ServerData.isServerDetected()

    override fun statusLine(): String = ServerData.status()

    override fun buildSettings(ui: IntegrationSettingsUi) {
        ui.hintKey("skysmapexposer.settings.server_data_intro")
        ui.configToggle("skysmapexposer.settings.server_data", "skysmapexposer.settings.server_data_tip", "serverData")
        val current = ui.edits.get<Int>("serverDataDistance")
        val steps = (Config.SERVER_DISTANCES + current).distinct().sorted().let { sorted ->
            sorted.filter { it != 0 } + sorted.filter { it == 0 }
        }
        ui.configSteps(
            "skysmapexposer.settings.server_data_distance",
            "skysmapexposer.settings.server_data_distance_tip",
            "serverDataDistance",
            steps,
        ) { if (it == 0) Ui.text("skysmapexposer.settings.server_data_furthest") else Ui.plural("skysmapexposer.settings.chunks", it) }
        ui.status({ ServerData.limitStatus() })
        ui.status({ ServerData.status() })
    }
}

/** Bobby client-side chunk cache integration. */
object BobbyIntegration : MapExposerIntegration {
    override val id = "bobby"
    override val displayName: String get() = Ui.text("skysmapexposer.integration.bobby_name")
    override val description: String get() = Ui.text("skysmapexposer.integration.bobby_desc")
    override val kind = IntegrationKind.CLIENT_MOD

    override fun isDetected(): Boolean = FillTarget.isInstalled("bobby")

    override fun statusLine(): String? = when {
        MapMods.bobbyServerSide -> Ui.text("skysmapexposer.serverdata.bobby_server_side")
        !isDetected() -> null
        "Bobby" in Config.farTerrain -> Ui.text("skysmapexposer.integration.far_target_active")
        else -> Ui.text("skysmapexposer.integration.far_target_inactive")
    }
}

/** Voxy client-side LOD renderer integration. */
object VoxyIntegration : MapExposerIntegration {
    override val id = "voxy"
    override val displayName: String get() = Ui.text("skysmapexposer.integration.voxy_name")
    override val description: String get() = Ui.text("skysmapexposer.integration.voxy_desc")
    override val kind = IntegrationKind.CLIENT_MOD

    override fun isDetected(): Boolean = FillTarget.isInstalled("voxy")

    override fun statusLine(): String? = when {
        !isDetected() -> null
        "Voxy" in Config.farTerrain -> Ui.text("skysmapexposer.integration.far_target_active")
        else -> Ui.text("skysmapexposer.integration.far_target_inactive")
    }
}

/** Distant Horizons client-side LOD renderer integration. */
object DistantHorizonsIntegration : MapExposerIntegration {
    override val id = "distant_horizons"
    override val displayName: String get() = Ui.text("skysmapexposer.integration.dh_name")
    override val description: String get() = Ui.text("skysmapexposer.integration.dh_desc")
    override val kind = IntegrationKind.CLIENT_MOD

    override fun isDetected(): Boolean = FillTarget.isInstalled("distanthorizons")

    override fun statusLine(): String? = when {
        !isDetected() -> null
        "Distant Horizons" in Config.farTerrain -> Ui.text("skysmapexposer.integration.far_target_active")
        else -> Ui.text("skysmapexposer.integration.far_target_inactive")
    }
}

/** Sky's Map Shapes integration (add shapes directly from map pins). */
object MapShapesIntegration : MapExposerIntegration {
    override val id = "skys_map_shapes"
    override val displayName: String get() = Ui.text("skysmapexposer.integration.map_shapes_name")
    override val description: String get() = Ui.text("skysmapexposer.integration.map_shapes_desc")
    override val kind = IntegrationKind.CLIENT_MOD

    override fun isDetected(): Boolean = FabricLoader.getInstance().isModLoaded("skysmapshapes")
}

/** Sky's Map Sync integration (shared friend positions when BlueMap has none). */
object MapSyncIntegration : MapExposerIntegration {
    override val id = "skys_map_sync"
    override val displayName: String get() = Ui.text("skysmapexposer.integration.map_sync_name")
    override val description: String get() = Ui.text("skysmapexposer.integration.map_sync_desc")
    override val kind = IntegrationKind.CLIENT_MOD

    override fun isDetected(): Boolean =
        FabricLoader.getInstance().isModLoaded("skysmapsync") ||
            FabricLoader.getInstance().objectShare.get(MapSyncPlayers.KEY) != null
}

/** Sky's Structure Map integration (shared dockable map panel stack). */
object StructureMapIntegration : MapExposerIntegration {
    override val id = "skys_structure_map"
    override val displayName: String get() = Ui.text("skysmapexposer.integration.structure_map_name")
    override val description: String get() = Ui.text("skysmapexposer.integration.structure_map_desc")
    override val kind = IntegrationKind.CLIENT_MOD

    override fun isDetected(): Boolean = FabricLoader.getInstance().isModLoaded("skysstructuremap")
}

/** Litematica integration (ping key yields to schematic pick block). */
object LitematicaIntegration : MapExposerIntegration {
    override val id = "litematica"
    override val displayName: String get() = Ui.text("skysmapexposer.integration.litematica_name")
    override val description: String get() = Ui.text("skysmapexposer.integration.litematica_desc")
    override val kind = IntegrationKind.CLIENT_MOD

    override fun isDetected(): Boolean = FabricLoader.getInstance().isModLoaded("litematica")
}

/** Xaero's World Map & Minimap integration. */
object XaeroIntegration : MapExposerIntegration {
    override val id = "xaero"
    override val displayName: String get() = Ui.text("skysmapexposer.integration.xaero_name")
    override val description: String get() = Ui.text("skysmapexposer.integration.xaero_desc")
    override val kind = IntegrationKind.CLIENT_MOD

    override fun isDetected(): Boolean = MapMods.xaeroWorldMap || MapMods.xaeroMinimap

    override fun statusLine(): String? = when {
        !isDetected() -> null
        MapMods.xaeroWorldMap && MapMods.xaeroMinimap -> Ui.text("skysmapexposer.integration.xaero_both")
        MapMods.xaeroWorldMap -> Ui.text("skysmapexposer.integration.xaero_worldmap_only")
        else -> Ui.text("skysmapexposer.integration.xaero_minimap_only")
    }
}

/** JourneyMap integration. */
object JourneyMapIntegration : MapExposerIntegration {
    override val id = "journeymap"
    override val displayName: String get() = Ui.text("skysmapexposer.integration.journeymap_name")
    override val description: String get() = Ui.text("skysmapexposer.integration.journeymap_desc")
    override val kind = IntegrationKind.CLIENT_MOD

    override fun isDetected(): Boolean = MapMods.journeyMap
}
