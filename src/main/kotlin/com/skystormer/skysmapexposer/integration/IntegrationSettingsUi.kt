package com.skystormer.skysmapexposer.integration

import com.skystormer.skysmapexposer.Config
import com.skystormer.skysmapexposer.Ui
import com.skystormer.skysmapexposer.gui.ButtonsEntry
import com.skystormer.skysmapexposer.gui.RowButton
import com.skystormer.skysmapexposer.gui.StatusEntry
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder
import me.shedaniel.clothconfig2.api.Requirement
import me.shedaniel.clothconfig2.gui.entries.BooleanListEntry
import me.shedaniel.clothconfig2.gui.entries.IntegerSliderEntry
import me.shedaniel.clothconfig2.gui.entries.StringListEntry
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style

/**
 * Builder passed to [MapExposerIntegration.buildSettings] so integrations can add entries to the
 * Integrations tab in [com.skystormer.skysmapexposer.gui.SettingsScreen] without depending on
 * internal settings screen classes.
 */
class IntegrationSettingsUi internal constructor(
    val parentScreen: Screen?,
    private val screenProvider: () -> Screen,
    private val entryBuilder: ConfigEntryBuilder,
    internal val edits: Config.Edits,
    private val tipWrapper: (String) -> Array<Component>,
) {
    internal val entries = ArrayList<AbstractConfigListEntry<*>>()

    /** The active settings screen instance (safe to pass as parent when opening sub-screens from buttons). */
    fun currentScreen(): Screen = screenProvider()

    /** Adds a muted inline explanation line. */
    fun hint(text: String) {
        entries += StatusEntry({ text }, StatusEntry.HINT)
    }

    /** Adds a muted inline explanation line from a translation key. */
    fun hintKey(key: String) {
        entries += StatusEntry({ Ui.text(key) }, StatusEntry.HINT)
    }

    /** Adds a dynamic status line (refreshed periodically while the settings screen is open). */
    fun status(text: () -> String, warning: Boolean = false) {
        entries += StatusEntry(text, if (warning) StatusEntry.WARNING else StatusEntry.STATUS)
    }

    /** Adds a boolean toggle saved when the user clicks Save. */
    fun toggle(
        label: String,
        tooltip: String?,
        value: Boolean,
        default: Boolean,
        onSave: (Boolean) -> Unit,
    ): BooleanListEntry = entryBuilder.startBooleanToggle(Component.literal(label), value)
        .setDefaultValue(default)
        .apply { if (tooltip != null) setTooltip(*splitLines(tooltip)) }
        .setSaveConsumer(onSave)
        .build()
        .also { entries += it }

    /** Adds an integer slider saved when the user clicks Save. */
    fun slider(
        label: String,
        tooltip: String?,
        value: Int,
        min: Int,
        max: Int,
        default: Int,
        format: (Int) -> String = { it.toString() },
        onSave: (Int) -> Unit,
    ): IntegerSliderEntry = entryBuilder.startIntSlider(Component.literal(label), value.coerceIn(min, max), min, max)
        .setDefaultValue(default.coerceIn(min, max))
        .setTextGetter { Component.literal(format(it)) }
        .apply { if (tooltip != null) setTooltip(*splitLines(tooltip)) }
        .setSaveConsumer(onSave)
        .build()
        .also { entries += it }

    /** Adds a text field saved when the user clicks Save. */
    fun stringField(
        label: String,
        tooltip: String?,
        value: String,
        default: String,
        onSave: (String) -> Unit,
    ): StringListEntry = entryBuilder.startStrField(Component.literal(label), value)
        .setDefaultValue(default)
        .apply { if (tooltip != null) setTooltip(*splitLines(tooltip)) }
        .setSaveConsumer(onSave)
        .build()
        .also { entries += it }

    /** Adds a row with an immediate action button. */
    fun button(
        label: String,
        buttonText: () -> String,
        tooltip: () -> String? = { null },
        active: () -> Boolean = { true },
        onPress: () -> Unit,
    ) {
        entries += ButtonsEntry(Component.literal(label), RowButton(buttonText, tooltip, active, onPress))
    }

    /** Adds a raw Cloth Config entry directly. */
    fun entry(entry: AbstractConfigListEntry<*>) {
        entries += entry
    }

    // ---- Built-in helpers tied to Config.Edits ----

    internal fun on(vararg switches: BooleanListEntry): Requirement =
        Requirement.all(*switches.map { Requirement.isTrue(it) }.toTypedArray())

    internal fun configToggle(
        key: String,
        tipKey: String,
        setting: String,
        needs: Requirement? = null,
    ): BooleanListEntry = entryBuilder.startBooleanToggle(Component.translatable(key), edits[setting])
        .setDefaultValue(edits.default<Boolean>(setting))
        .setTooltip(*tipWrapper(tipKey))
        .setSaveConsumer { edits[setting] = it }
        .apply { if (needs != null) setRequirement(needs) }
        .build()
        .also { entries += it }

    internal fun configSlider(
        key: String,
        tipKey: String,
        setting: String,
        min: Int,
        max: Int,
        needs: Requirement? = null,
        text: (Int) -> String,
    ): IntegerSliderEntry = entryBuilder.startIntSlider(
        Component.translatable(key),
        edits.get<Int>(setting).coerceIn(min, max),
        min,
        max,
    )
        .setDefaultValue(edits.default<Int>(setting).coerceIn(min, max))
        .setTextGetter { Component.literal(text(it)) }
        .setTooltip(*tipWrapper(tipKey))
        .setSaveConsumer { edits[setting] = it }
        .apply { if (needs != null) setRequirement(needs) }
        .build()
        .also { entries += it }

    internal fun configSteps(
        key: String,
        tipKey: String,
        setting: String,
        steps: List<Int>,
        place: (Int) -> Int = { steps.indexOf(it) },
        text: (Int) -> String,
    ): IntegerSliderEntry {
        val shown = place(edits[setting]).coerceIn(0, steps.lastIndex)
        val default = place(edits.default(setting)).coerceIn(0, steps.lastIndex)
        return entryBuilder.startIntSlider(Component.translatable(key), shown, 0, steps.lastIndex)
            .setDefaultValue(default)
            .setTextGetter { Component.literal(text(steps[it])) }
            .setTooltip(*tipWrapper(tipKey))
            .setSaveConsumer { if (it != shown) edits[setting] = steps[it] }
            .build()
            .also { entries += it }
    }

    internal fun configString(
        key: String,
        tipKey: String,
        setting: String,
        needs: Requirement? = null,
    ): StringListEntry = entryBuilder.startStrField(Component.translatable(key), edits[setting])
        .setDefaultValue(edits.default<String>(setting))
        .setTooltip(*tipWrapper(tipKey))
        .setSaveConsumer { edits[setting] = it }
        .apply { if (needs != null) setRequirement(needs) }
        .build()
        .also { entries += it }

    internal fun buttonKey(
        key: String,
        text: () -> String,
        tip: () -> String? = { null },
        active: () -> Boolean = { true },
        press: () -> Unit,
    ) {
        entries += ButtonsEntry(Component.translatable(key), RowButton(text, tip, active, press))
    }

    //? if >=26.4 {
    /*private fun splitLines(text: String): Array<Component> =
        Minecraft.getInstance().font.splitter.splitLines(text, TIP_WIDTH, Style.EMPTY)
            .map { Component.literal(it.getString(Int.MAX_VALUE)) }.toTypedArray()
    *///?} else {
    private fun splitLines(text: String): Array<Component> =
        Minecraft.getInstance().font.splitter.splitLines(text, TIP_WIDTH, Style.EMPTY)
            .map { Component.literal(it.string) }.toTypedArray()
    //?}

    private companion object {
        const val TIP_WIDTH = 220
    }
}
