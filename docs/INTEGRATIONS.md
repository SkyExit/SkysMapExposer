# Integration System Guide

Sky's Map Exposer exposes a lightweight integration API (`com.skystormer.skysmapexposer.integration`) so optional Fabric client mods and server plugins can appear in the **Integrations** settings tab, report detection status, hook into lifecycle events, and provide their own settings UI.

> **Note:** Core BlueMap sync (overlay tiles, markers, players, live sync, downloads) is a core feature and does not appear in the Integrations tab.

## 1. Implementing `MapExposerIntegration`

Implement `com.skystormer.skysmapexposer.integration.MapExposerIntegration`:

```kotlin
class MyIntegration : MapExposerIntegration {
    override val id = "my_mod"
    override val displayName = "My Mod"
    override val description = "Adds extra map tools."
    override val kind = IntegrationKind.CLIENT_MOD // or SERVER_PLUGIN / CLIENT_AND_SERVER
    override val hasSettings = true

    override fun isDetected(): Boolean =
        FabricLoader.getInstance().isModLoaded("mymod")

    override fun statusLine(): String? = "Ready"

    override fun buildSettings(ui: IntegrationSettingsUi) {
        ui.toggle(
            label = "Enable My Mod sync",
            tooltip = "Turns the integration on or off.",
            value = MyConfig.enabled,
            default = true,
        ) { MyConfig.enabled = it }
    }

    override fun onSettingsSaved() {
        MyConfig.save()
    }
}
```

## 2. Registering Your Integration

### Option A: `fabric.mod.json` entrypoint (recommended)

```json
{
  "entrypoints": {
    "skysmapexposer-integration": [
      "com.example.MyIntegration"
    ]
  }
}
```

The class must have a public no-arg constructor (Kotlin `object` instances should be registered via Option B or a thin wrapper class).

### Option B: Dynamic registration via Fabric `objectShare` (no hard dependency)

```kotlin
@Suppress("UNCHECKED_CAST")
val register = FabricLoader.getInstance().objectShare
    .get("skysmapexposer:register_integration") as? Consumer<MapExposerIntegration>
register?.accept(MyIntegration())
```

### Option C: Direct call

If you depend on Sky's Map Exposer directly, call `Integrations.register(MyIntegration())`.

## 3. UI Presentation in Settings

- **Detected Mods & Server Plugins** are shown at the top of the **Integrations** tab. Integrations with `hasSettings = true` expand automatically.
- **Supported — Not Installed / Not Detected** integrations appear in a separate rubric below, folded by default.
- Exceptions thrown inside `isDetected()` or lifecycle hooks are caught and logged without crashing the game or blocking other integrations.

## 4. Reference Example: BlueMap Web Markers

`com.skystormer.skysmapexposer.integration.bmwebmarkers` demonstrates how to integrate with a server plugin:
1. Probe an HTTP endpoint on `session.blueMap` inside `onSessionStart(session)` (`GET api/bm-editor/status`).
2. Optionally receive a server-verified auth token over a Fabric plugin messaging channel (`bmwebmarkers:auth`).
3. Render procedural textures for SVG icons, add filter kinds, and offer context-menu actions (`Publish to BlueMap…`).
