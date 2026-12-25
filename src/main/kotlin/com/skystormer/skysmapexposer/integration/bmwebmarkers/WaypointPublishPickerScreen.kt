package com.skystormer.skysmapexposer.integration.bmwebmarkers

import com.skystormer.skysmapexposer.Config
import com.skystormer.skysmapexposer.MapMods
import com.skystormer.skysmapexposer.Ui
import com.skystormer.skysmapexposer.gui.PickerScreen
import com.skystormer.skysmapexposer.gui.SafeTooltip
import com.skystormer.skysmapexposer.waypoints.ShareableWaypoint
import com.skystormer.skysmapexposer.waypoints.WaypointRules
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

/**
 * Picker screen opened from the Integrations settings tab so players can choose any of their
 * waypoints and publish it to BlueMap Web Markers as a POI, Area, or Train Station.
 */
class WaypointPublishPickerScreen(
    parent: Screen?,
    private var dimensionId: String,
    private var entries: List<ShareableWaypoint>,
) : PickerScreen(parent, Component.translatable("skysmapexposer.integration.bmwm_pick_waypoint"), widest = 240, most = 8) {

    private var onPage: List<ShareableWaypoint> = emptyList()

    override fun init() {
        val fixed = (font.lineHeight + GAP) + (ROW + GAP * 2) + (ROW + GAP) + (font.lineHeight + GAP * 2) + ROW
        val sets = entries.map { it.set }.distinct().size
        val name = Ui.nameOf(dimensionId)

        var y = start(fixed) + font.lineHeight + GAP
        addRenderableWidget(
            Button.builder(
                Component.translatable("skysmapexposer.screen.in", entries.size, name, if (sets > 1) Ui.text("skysmapexposer.screen.from_sets", sets) else ""),
            ) { nextDimension() }
                .bounds(left, y, listWidth, ROW)
                .tooltip(SafeTooltip.of(Ui.text("skysmapexposer.screen.shows_waypoints_next_overworld")))
                .build(),
        )
        y += ROW + GAP * 2

        val arrows = ROW + GAP
        val box = search(y, listWidth - arrows * 2, "skysmapexposer.screen.search_waypoints")
        list.previous = arrow(-1, left + listWidth - arrows * 2 + GAP, y, ROW, ROW)
        list.next = arrow(1, left + listWidth - arrows + GAP, y, ROW, ROW)
        y += ROW + GAP

        y = rows(y) { row ->
            val picked = onPage.getOrNull(row) ?: return@rows
            val wp = picked.waypoint
            Ui.open(
                PublishMarkerScreen(
                    parent = this,
                    dimensionId = dimensionId,
                    initialName = wp.name,
                    x = wp.x.toDouble(),
                    y = if (wp.yIncluded) wp.y.toDouble() else WaypointRules.UNKNOWN_Y.toDouble(),
                    z = wp.z.toDouble(),
                    initialColorHex = PublishMarkerScreen.hexFromWaypointColour(wp.color),
                ),
            )
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL) { onClose() }.bounds(left, y, listWidth, ROW).build())
        setInitialFocus(box)
        showPage()
    }

    private fun nextDimension() {
        val next = Config.nextDimension(dimensionId)
        dimensionId = next
        entries = MapMods.adapter?.myWaypoints(next)?.second.orEmpty()
        pages.page = 0
        rebuildWidgets()
    }

    override fun showPage() {
        val typed = wanted
        val shown = entries.filter { typed.isEmpty() || typed in it.name.lowercase() || typed in it.set.lowercase() }
        val empty = if (entries.isEmpty()) Ui.text("skysmapexposer.screen.you_have_no_waypoints") else Ui.text("skysmapexposer.screen.none_by_that_name")
        onPage = list.show(shown, empty, { it.label }) { SafeTooltip.of(Ui.text("skysmapexposer.screen.set", it.set)) }
        pageLine(Component.translatable("skysmapexposer.integration.bmwm_page_count", pages.page + 1, pages.count, shown.size))
    }
}
