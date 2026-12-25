package com.skystormer.skysmapexposer.integration

import com.skystormer.skysmapexposer.Log
import com.skystormer.skysmapexposer.Session
import com.skystormer.skysmapexposer.integration.bmwebmarkers.BlueMapWebMarkersIntegration
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import java.util.concurrent.CopyOnWriteArrayList
import java.util.function.Consumer

/**
 * Central registry for optional mod and server-plugin integrations.
 *
 * Built-in integrations are registered during [init]. External Fabric mods may register via:
 * - `"skysmapexposer-integration"` entrypoint in `fabric.mod.json`
 * - [register] directly
 * - Fabric's object share under [REGISTER_KEY] (`Consumer<MapExposerIntegration>`)
 */
object Integrations {
    const val ENTRYPOINT = "skysmapexposer-integration"
    const val REGISTER_KEY = "skysmapexposer:register_integration"

    private val registered = CopyOnWriteArrayList<MapExposerIntegration>()
    @Volatile
    private var initialized = false

    /** Initializes built-in integrations, exposes the dynamic registration hook, and loads Fabric entrypoints. */
    fun init() {
        if (initialized) return
        initialized = true
        registerDefaults()
        try {
            FabricLoader.getInstance().objectShare.put(
                REGISTER_KEY,
                Consumer<MapExposerIntegration> { integration -> register(integration) },
            )
        } catch (e: Throwable) {
            Log.warn("Could not expose integration registration hook in objectShare: {}", e.toString())
        }
        try {
            val external = FabricLoader.getInstance().getEntrypoints(ENTRYPOINT, MapExposerIntegration::class.java)
            for (integration in external) register(integration)
        } catch (e: Throwable) {
            Log.warn("Could not load '{}' entrypoints: {}", ENTRYPOINT, e.toString())
        }
        for (integration in registered) {
            Log.guarded("Could not initialize integration '${integration.id}'") { integration.onInit() }
        }
    }

    private fun registerDefaults() {
        listOf(
            VssIntegration,
            BlueMapWebMarkersIntegration,
            BobbyIntegration,
            VoxyIntegration,
            DistantHorizonsIntegration,
            MapShapesIntegration,
            MapSyncIntegration,
            StructureMapIntegration,
            LitematicaIntegration,
            XaeroIntegration,
            JourneyMapIntegration,
        ).forEach(::addIfAbsent)
    }

    /**
     * Registers [integration] if no integration with the same [MapExposerIntegration.id] exists yet.
     * Returns true if it was added.
     */
    fun register(integration: MapExposerIntegration): Boolean {
        if (!addIfAbsent(integration)) return false
        if (initialized) {
            Log.guarded("Could not initialize integration '${integration.id}'") { integration.onInit() }
        }
        return true
    }

    private fun addIfAbsent(integration: MapExposerIntegration): Boolean = synchronized(registered) {
        if (registered.any { it.id == integration.id }) return false
        registered.add(integration)
        true
    }

    /** All registered integrations in registration order. */
    fun all(): List<MapExposerIntegration> = registered.toList()

    /** Integrations whose mod or server plugin is currently detected. */
    fun detected(): List<MapExposerIntegration> = registered.filter(::isDetectedSafely)

    /** Integrations that are supported but currently not installed / not detected. */
    fun notDetected(): List<MapExposerIntegration> = registered.filterNot(::isDetectedSafely)

    /** Whether [integration] reports itself as detected; exceptions are caught and treated as not detected. */
    fun isDetectedSafely(integration: MapExposerIntegration): Boolean = try {
        integration.isDetected()
    } catch (e: Throwable) {
        Log.warn("Integration '{}' failed detection check: {}", integration.id, e.toString())
        false
    }

    fun joined(session: Session?) {
        for (integration in registered) {
            Log.guarded("Integration '${integration.id}' failed onJoin") { integration.onJoin(session) }
        }
    }

    fun sessionStarted(session: Session) {
        for (integration in registered) {
            Log.guarded("Integration '${integration.id}' failed onSessionStart") { integration.onSessionStart(session) }
        }
    }

    fun left() {
        for (integration in registered) {
            Log.guarded("Integration '${integration.id}' failed onLeave") { integration.onLeave() }
        }
    }

    fun tick(client: Minecraft) {
        for (integration in registered) {
            Log.guarded("Integration '${integration.id}' failed onTick") { integration.onTick(client) }
        }
    }

    fun settingsSaved() {
        for (integration in registered) {
            Log.guarded("Integration '${integration.id}' failed onSettingsSaved") { integration.onSettingsSaved() }
        }
    }

    /** Clears all registrations (for unit tests). */
    internal fun resetForTest() {
        registered.clear()
        initialized = false
    }
}
