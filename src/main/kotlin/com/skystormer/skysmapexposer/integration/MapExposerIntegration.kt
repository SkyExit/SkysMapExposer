package com.skystormer.skysmapexposer.integration

import com.skystormer.skysmapexposer.Session
import net.minecraft.client.Minecraft

/** What kind of external software an integration connects to. */
enum class IntegrationKind(val key: String) {
    CLIENT_MOD("skysmapexposer.integration.kind_mod"),
    SERVER_PLUGIN("skysmapexposer.integration.kind_plugin"),
    CLIENT_AND_SERVER("skysmapexposer.integration.kind_mod_or_plugin"),
}

/**
 * Public contract for optional mod and server-plugin integrations in Sky's Map Exposer.
 *
 * Third-party Fabric mods can register an implementation in either of two ways:
 * 1. Declare a `"skysmapexposer-integration"` entrypoint in `fabric.mod.json` pointing to a class
 *    with a public no-arg constructor implementing [MapExposerIntegration].
 * 2. Pass an instance to [Integrations.register] (or via Fabric's object share under
 *    [Integrations.REGISTER_KEY]).
 *
 * Core features such as BlueMap terrain/marker sync are NOT integrations and do not appear in the
 * Integrations settings tab.
 */
interface MapExposerIntegration {
    /** Stable unique identifier (e.g. `"vss"`, `"bluemap_web_markers"`). */
    val id: String

    /** Human-readable name shown in the Integrations settings tab. */
    val displayName: String

    /** Short explanation shown inside this integration's settings entry. */
    val description: String

    /** Whether this integration connects to a client mod, a server plugin, or both. */
    val kind: IntegrationKind

    /** Optional project homepage / repository URL for developers and users. */
    val url: String? get() = null

    /**
     * True if [buildSettings] contributes interactive controls. Detected integrations with settings
     * start expanded in the Integrations tab so players find their options right away.
     */
    val hasSettings: Boolean get() = false

    /**
     * Whether the target mod or server plugin is currently detected.
     * For server plugins, return true when the plugin was detected on the connected server.
     */
    fun isDetected(): Boolean

    /** Optional dynamic status text displayed inside this integration's group. */
    fun statusLine(): String? = null

    /** Contributes settings entries to the Integrations tab when the settings screen opens. */
    fun buildSettings(ui: IntegrationSettingsUi) {}

    /** Called after the user clicks Save on the settings screen. */
    fun onSettingsSaved() {}

    /** Called once during client initialization after registration. */
    fun onInit() {}

    /** Called after joining a world or server; [session] is null when no BlueMap is configured. */
    fun onJoin(session: Session?) {}

    /** Called whenever a BlueMap [Session] starts or restarts for the connected server. */
    fun onSessionStart(session: Session) {}

    /** Called when leaving the world or disconnecting. */
    fun onLeave() {}

    /** Called once per client tick. */
    fun onTick(client: Minecraft) {}
}
