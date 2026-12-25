package com.skystormer.skysmapexposer.integration.bmwebmarkers

import com.skystormer.skysmapexposer.Session
import com.skystormer.skysmapexposer.Ui
import com.skystormer.skysmapexposer.background
import com.skystormer.skysmapexposer.gui.SafeTooltip
import com.skystormer.skysmapexposer.integration.bmwebmarkers.BlueMapWebMarkersClient.PublishRequest
import com.skystormer.skysmapexposer.integration.bmwebmarkers.BlueMapWebMarkersClient.PublishType
import com.skystormer.skysmapexposer.integration.bmwebmarkers.BlueMapWebMarkersClient.TrainLineInfo
import com.skystormer.skysmapexposer.pins.MarkerFilter
import com.skystormer.skysmapexposer.waypoints.WaypointRules
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import java.util.Locale

/**
 * Dialog screen for publishing a waypoint or map location directly to BlueMap Web Markers
 * (Marker Studio) under the player's own name as a POI, Area (2D polygon), or Train Station.
 */
class PublishMarkerScreen(
    private val parent: Screen?,
    private val dimensionId: String,
    initialName: String,
    private val x: Double,
    private val y: Double,
    private val z: Double,
    initialColorHex: String? = null,
    initialType: PublishType = PublishType.POI,
    /** Optional `[minX, minZ, maxX, maxZ]` block bounds from a dragged map selection. */
    private val areaBounds: DoubleArray? = null,
) : Screen(Component.translatable("skysmapexposer.integration.bmwm_publish_title")) {

    private var nameText = initialName.trim().take(128)
    private var selectedType = initialType
    private var colorIndex = initialColorIndex(initialColorHex)
    private var areaRadiusIndex = AREA_RADII.indexOf(32).coerceAtLeast(0)

    private var trainLines: List<TrainLineInfo> = emptyList()
    private var trainLinesLoaded = false
    private val selectedLineIds = LinkedHashSet<String>()

    private var statusMessage = ""
    private var statusIsError = false
    private var publishing = false

    private var nameBox: EditBox? = null
    private var publishButton: Button? = null

    private val mapId: String?
        get() = Session.current?.server?.markersFor(dimensionId)

    private val username: String
        get() = Minecraft.getInstance().user.name

    override fun init() {
        val listWidth = minOf(280, width - 32)
        val left = (width - listWidth) / 2
        val half = (listWidth - GAP) / 2

        val mapLabel = mapId ?: "?"
        var yPos = maxOf(16, (height - 220) / 2)

        addRenderableWidget(StringWidget(left, yPos, listWidth, font.lineHeight, title, font))
        yPos += font.lineHeight + 3

        val subtitle = Ui.text("skysmapexposer.integration.bmwm_publish_as", username, mapLabel)
        addRenderableWidget(StringWidget(left, yPos, listWidth, font.lineHeight, Component.literal("§7$subtitle"), font))
        yPos += font.lineHeight + GAP + 2

        val coords = Ui.text(
            "skysmapexposer.integration.bmwm_publish_coords",
            x.toInt(),
            y.toInt(),
            z.toInt(),
            Ui.nameOf(dimensionId),
        )
        addRenderableWidget(StringWidget(left, yPos, listWidth, font.lineHeight, Component.literal("§7$coords"), font))
        yPos += font.lineHeight + GAP + 4

        val box = EditBox(font, left, yPos, listWidth, ROW, Component.translatable("skysmapexposer.integration.bmwm_publish_name_label"))
        box.setMaxLength(128)
        box.setHint(Component.translatable("skysmapexposer.integration.bmwm_publish_name_hint"))
        box.value = nameText
        box.setResponder {
            nameText = it
            updatePublishButton()
        }
        addRenderableWidget(box)
        nameBox = box
        yPos += ROW + GAP

        // Type & Color selectors
        addRenderableWidget(
            Button.builder(Component.literal(Ui.text("skysmapexposer.integration.bmwm_publish_type", selectedType.label))) {
                val values = PublishType.entries
                selectedType = values[(values.indexOf(selectedType) + 1) % values.size]
                if (selectedType == PublishType.TRAIN_STATION) loadTrainLinesIfNeeded()
                rebuildWidgets()
            }.bounds(left, yPos, half, ROW).build(),
        )
        val dye = PALETTE[colorIndex]
        val hex = hexOf(dye)
        addRenderableWidget(
            Button.builder(Component.literal(Ui.text("skysmapexposer.integration.bmwm_publish_color", dye.label))) {
                colorIndex = (colorIndex + 1) % PALETTE.size
                rebuildWidgets()
            }.bounds(left + half + GAP, yPos, listWidth - half - GAP, ROW)
                .tooltip(SafeTooltip.of(hex)).build(),
        )
        yPos += ROW + GAP

        // Type-specific options
        when (selectedType) {
            PublishType.POI -> {
                addRenderableWidget(
                    StringWidget(
                        left,
                        yPos + 4,
                        listWidth,
                        font.lineHeight,
                        Component.literal("§7" + Ui.text("skysmapexposer.integration.bmwm_poi_hint")),
                        font,
                    ),
                )
                yPos += ROW + GAP
            }
            PublishType.AREA -> {
                if (areaBounds != null) {
                    val w = kotlin.math.abs(areaBounds[2] - areaBounds[0]).toInt()
                    val h = kotlin.math.abs(areaBounds[3] - areaBounds[1]).toInt()
                    addRenderableWidget(
                        StringWidget(
                            left,
                            yPos + 4,
                            listWidth,
                            font.lineHeight,
                            Component.literal("§7" + Ui.text("skysmapexposer.integration.bmwm_area_selection", w, h)),
                            font,
                        ),
                    )
                } else {
                    val r = AREA_RADII[areaRadiusIndex]
                    addRenderableWidget(
                        Button.builder(Component.literal(Ui.text("skysmapexposer.integration.bmwm_area_radius", r, r * 2))) {
                            areaRadiusIndex = (areaRadiusIndex + 1) % AREA_RADII.size
                            rebuildWidgets()
                        }.bounds(left, yPos, listWidth, ROW).build(),
                    )
                }
                yPos += ROW + GAP
            }
            PublishType.TRAIN_STATION -> {
                loadTrainLinesIfNeeded()
                if (!trainLinesLoaded) {
                    addRenderableWidget(
                        StringWidget(
                            left,
                            yPos + 4,
                            listWidth,
                            font.lineHeight,
                            Component.literal("§7" + Ui.text("skysmapexposer.integration.bmwm_lines_loading")),
                            font,
                        ),
                    )
                    yPos += ROW + GAP
                } else if (trainLines.isEmpty()) {
                    addRenderableWidget(
                        StringWidget(
                            left,
                            yPos + 4,
                            listWidth,
                            font.lineHeight,
                            Component.literal("§7" + Ui.text("skysmapexposer.integration.bmwm_lines_none")),
                            font,
                        ),
                    )
                    yPos += ROW + GAP
                } else {
                    val cols = minOf(3, trainLines.size)
                    val cellW = (listWidth - GAP * (cols - 1)) / cols
                    val shownLines = trainLines.take(6)
                    shownLines.forEachIndexed { idx, line ->
                        val col = idx % cols
                        val row = idx / cols
                        val active = line.id in selectedLineIds
                        val mark = if (active) "§a☑ " else "§7☐ "
                        addRenderableWidget(
                            Button.builder(Component.literal("$mark§r${line.name}")) {
                                if (!selectedLineIds.add(line.id)) selectedLineIds.remove(line.id)
                                rebuildWidgets()
                            }.bounds(left + col * (cellW + GAP), yPos + row * (ROW + 2), cellW, ROW).build(),
                        )
                    }
                    val totalRows = (shownLines.size + cols - 1) / cols
                    yPos += totalRows * (ROW + 2) + GAP
                }
            }
        }

        if (statusMessage.isNotBlank()) {
            val prefix = if (statusIsError) "§c" else "§7"
            addRenderableWidget(StringWidget(left, yPos, listWidth, font.lineHeight, Component.literal("$prefix$statusMessage"), font))
            yPos += font.lineHeight + GAP
        }

        publishButton = addRenderableWidget(
            Button.builder(Component.translatable("skysmapexposer.integration.bmwm_publish_confirm")) { submit() }
                .bounds(left, yPos, half, ROW)
                .build(),
        )
        addRenderableWidget(
            Button.builder(CommonComponents.GUI_CANCEL) { onClose() }
                .bounds(left + half + GAP, yPos, listWidth - half - GAP, ROW)
                .build(),
        )
        setInitialFocus(box)
        updatePublishButton()
    }

    private fun updatePublishButton() {
        publishButton?.active = !publishing && nameText.isNotBlank() && mapId != null && BlueMapWebMarkersIntegration.status != null
    }

    private fun loadTrainLinesIfNeeded() {
        if (trainLinesLoaded) return
        val session = Session.current ?: return
        val targetMap = mapId ?: return
        val player = username
        background("SkysMapExposer bmwm lines") {
            val loaded = BlueMapWebMarkersClient.fetchTrainLines(session.blueMap, targetMap, player)
            minecraft.execute {
                trainLines = loaded
                trainLinesLoaded = true
                if (minecraft.gui.screen() === this) rebuildWidgets()
            }
        }
    }

    private fun submit() {
        val session = Session.current
        val pluginStatus = BlueMapWebMarkersIntegration.status
        val targetMap = mapId
        if (session == null || pluginStatus == null || targetMap == null) {
            statusMessage = Ui.text("skysmapexposer.integration.bmwm_not_detected")
            statusIsError = true
            rebuildWidgets()
            return
        }
        val cleanName = nameText.trim()
        if (cleanName.isEmpty()) return

        publishing = true
        statusIsError = false
        statusMessage = Ui.text("skysmapexposer.integration.bmwm_publishing")
        updatePublishButton()
        val req = PublishRequest(
            mapId = targetMap,
            type = selectedType,
            name = cleanName,
            x = x,
            y = y,
            z = z,
            colorHex = hexOf(PALETTE[colorIndex]),
            areaHalfSize = AREA_RADII[areaRadiusIndex],
            areaBounds = areaBounds,
            trainLineIds = if (selectedType == PublishType.TRAIN_STATION) selectedLineIds.toList() else emptyList(),
        )
        val player = username
        background("SkysMapExposer bmwm publish") {
            val result = try {
                BlueMapWebMarkersClient.publish(session.blueMap, pluginStatus, player, req)
            } catch (e: Exception) {
                BlueMapWebMarkersClient.PublishResult(false, null, e.message ?: e.javaClass.simpleName)
            }
            minecraft.execute {
                publishing = false
                if (result.ok) {
                    session.markers.refreshNow(targetMap)
                    Ui.open(parent)
                    Ui.tell("§a${result.message}")
                } else {
                    statusIsError = true
                    statusMessage = result.message
                    if (minecraft.gui.screen() === this) rebuildWidgets()
                }
            }
        }
    }

    //? if >=26.4 {
    /*override fun extractRenderState(graphics: GuiGraphicsExtractor) {
        super.extractRenderState(graphics)
    *///?} else {
    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
    //?}
        // Draw a small crisp color swatch beside the screen title so the selected color is unmistakable.
        val listWidth = minOf(280, width - 32)
        val left = (width - listWidth) / 2
        val swatchX = left + listWidth - 14
        val swatchY = maxOf(16, (height - 220) / 2)
        val rgb = PALETTE[colorIndex].rgb
        graphics.fill(swatchX - 1, swatchY - 1, swatchX + 11, swatchY + 11, 0xFF111827.toInt())
        graphics.fill(swatchX, swatchY, swatchX + 10, swatchY + 10, (0xFF000000.toInt()) or rgb)
    }

    override fun onClose() {
        Ui.open(parent)
    }

    companion object {
        private const val ROW = 20
        private const val GAP = 4
        private val PALETTE = MarkerFilter.Dye.entries.toList()
        private val AREA_RADII = listOf(16, 32, 50, 64, 100, 128, 256)

        private fun hexOf(dye: MarkerFilter.Dye): String =
            String.format(Locale.ROOT, "#%06x", dye.rgb and 0xFFFFFF)

        private fun initialColorIndex(hex: String?): Int {
            val chosen = hex ?: BlueMapWebMarkersClient.currentDefaultColor()
            if (chosen != null) {
                val cleaned = chosen.trim().removePrefix("#")
                cleaned.toIntOrNull(16)?.let { rgb ->
                    return PALETTE.indexOf(MarkerFilter.nearestDye(rgb)).coerceAtLeast(0)
                }
            }
            return PALETTE.indexOf(MarkerFilter.Dye.BLUE).coerceAtLeast(0)
        }

        fun hexFromWaypointColour(colorIndex: Int): String {
            val rgb = WaypointRules.RGB[colorIndex.coerceIn(0, WaypointRules.RGB.lastIndex)]
            return String.format(Locale.ROOT, "#%06x", rgb and 0xFFFFFF)
        }
    }
}
