package com.skystormer.skysmapexposer.pins

import com.skystormer.skysmapexposer.packXZ
import com.skystormer.skysmapexposer.Config
import com.skystormer.skysmapexposer.MapExposerClient
import com.skystormer.skysmapexposer.MapMods
import com.skystormer.skysmapexposer.Ui
import com.skystormer.skysmapexposer.integration.bmwebmarkers.BlueMapWebMarkersIcons
import com.skystormer.skysmapexposer.integration.bmwebmarkers.BlueMapWebMarkersIntegration
import com.skystormer.skysmapexposer.waypoints.WaypointRules
import net.minecraft.client.Minecraft
import java.text.Normalizer
import java.util.IdentityHashMap
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * The filter for BlueMap's markers and your waypoints, the same on every map: what is searched for
 * and picked in the Find markers panel ([com.skystormer.skysmapexposer.gui.FindPanel]) and list,
 * which markers and waypoints match it, and so which the maps leave out.
 *
 * Markers are left out in one place for every map ([MapPins.pinsFor]); waypoints are the map's own,
 * so each map asks [hidesWaypoint] as it draws one. Players, pings and outlines are never filtered.
 * The filter lasts until it is cleared or you leave the world, so markers are never missing the next
 * day for a reason you forgot. Client thread.
 */
object MarkerFilter {

    // Up here because [Rules] uses them as soon as there is one, which is while this object is made.
    // The apostrophes go first: taken apart, a lone ´ is a space and an accent.
    private val QUOTES = Regex("[´`‘’ʼ′]")
    private val ACCENTS = Regex("\\p{M}+")
    private val COLOUR_CODE = Regex("§.")
    private val SPACES = Regex("\\s+")

    /** What something on the map is, by its icon for a marker or kind for an outline. */
    enum class Kind(private val key: String, private val tipKey: String, val waypoint: Boolean = false) {
        SHOP("skysmapexposer.find.shops", "skysmapexposer.find.shops_tip"),
        BANNER("skysmapexposer.find.banners", "skysmapexposer.find.banners_tip"),
        MARKER("skysmapexposer.find.markers", "skysmapexposer.find.markers_tip"),
        TRAIN("skysmapexposer.find.trains", "skysmapexposer.find.trains_tip"),
        AREA("skysmapexposer.find.areas", "skysmapexposer.find.areas_tip"),
        WAYPOINT("skysmapexposer.find.waypoints", "skysmapexposer.find.waypoints_tip", waypoint = true),
        TEMPORARY("skysmapexposer.find.temporary", "skysmapexposer.find.temporary_tip", waypoint = true),
        DEATH("skysmapexposer.find.deaths", "skysmapexposer.find.deaths_tip", waypoint = true),
        ;

        val label: String get() = Ui.text(key)
        val tip: String get() = Ui.text(tipKey)
    }

    /** Minecraft's 16 dye colours, which banners come in and waypoint colours are sorted into ([ofWaypoint]). */
    enum class Dye(val rgb: Int) {
        WHITE(0xF9FFFE),
        LIGHT_GRAY(0x9D9D97),
        GRAY(0x474F52),
        BLACK(0x1D1D21),
        BROWN(0x835432),
        RED(0xB02E26),
        ORANGE(0xF9801D),
        YELLOW(0xFED83D),
        LIME(0x80C71F),
        GREEN(0x5E7C16),
        CYAN(0x169C9C),
        LIGHT_BLUE(0x3AB3DA),
        BLUE(0x3C44AA),
        PURPLE(0x8932B8),
        MAGENTA(0xC74EBD),
        PINK(0xF38BAA),
        ;

        /** The game's own name for it, in its language. */
        val label: String get() = Ui.text("color.minecraft.${name.lowercase()}")
    }

    /** The dye each of the 21 waypoint colours counts as, by its number in [WaypointRules.RGB]. */
    private val BY_WAYPOINT_COLOUR = listOf(
        Dye.BLACK, Dye.BLUE, Dye.GREEN, Dye.CYAN, Dye.RED, Dye.PURPLE, Dye.ORANGE, Dye.LIGHT_GRAY,
        Dye.GRAY, Dye.BLUE, Dye.LIME, Dye.LIGHT_BLUE, Dye.RED, Dye.MAGENTA, Dye.YELLOW, Dye.WHITE,
        Dye.MAGENTA, Dye.LIGHT_BLUE, Dye.LIME, Dye.PINK, Dye.BROWN,
    )

    fun ofWaypoint(colour: Int): Dye = BY_WAYPOINT_COLOUR[colour.coerceIn(0, BY_WAYPOINT_COLOUR.lastIndex)]

    /** The [Dye] whose RGB is nearest [rgb] (0xRRGGBB). */
    fun nearestDye(rgb: Int): Dye {
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        return Dye.entries.minBy { dye ->
            val dr = r - ((dye.rgb shr 16) and 0xFF)
            val dg = g - ((dye.rgb shr 8) and 0xFF)
            val db = b - (dye.rgb and 0xFF)
            dr * dr + dg * dg + db * db
        }
    }

    /**
     * A marker, outline or waypoint, as the filter and the list see it: at block ([x], [y], [z]) of
     * [dimension], [y] null where the map does not know it. [dye] is null for a marker with no
     * colour of its own (a shop, spawn); [point] is the BlueMap marker, [outline] the area/train line.
     */
    data class Item(
        val name: String, val set: String, val x: Int, val y: Int?, val z: Int, val kind: Kind, val dye: Dye?, val dimension: String,
        val point: Markers.Point? = null,
        val outline: Markers.Outline? = null,
    ) {
        /** What the search looks in: name, set and coordinates, [plain]. */
        internal val searched: String by lazy(LazyThreadSafetyMode.NONE) { plain("$name $set $x ${y ?: ""} $z") }
    }

    /**
     * A waypoint of [dimension], the same from every map: [set] is the set or group it is in, [colour]
     * the number of its colour as waypoints are shared ([ofWaypoint]). One that is where you died is
     * that before it is [temporary].
     */
    fun waypoint(name: String, set: String, x: Int, y: Int?, z: Int, death: Boolean, temporary: Boolean, colour: Int, dimension: String) =
        Item(name, set, x, y, z, if (death) Kind.DEATH else if (temporary) Kind.TEMPORARY else Kind.WAYPOINT, ofWaypoint(colour), dimension)

    /**
     * What is asked for. An empty choice asks for nothing in particular; several choices in one row
     * (two colours) let in either, and every row in use has to agree.
     *
     * @property sets waypoint sets (JourneyMap's groups): picking one leaves out everything that is in none.
     * @property within blocks from you, 0 for any distance.
     * @property unsaved only BlueMap's markers with no waypoint of yours at the same block.
     */
    data class Rules(
        val search: String = "",
        val kinds: Set<Kind> = emptySet(),
        val dyes: Set<Dye> = emptySet(),
        val sets: Set<String> = emptySet(),
        val within: Int = 0,
        val unsaved: Boolean = false,
    ) {
        /** The words of [search], each of which has to be somewhere in what is searched. */
        private val words: List<String> = plain(search).split(' ').filter { it.isNotEmpty() }

        val active: Boolean get() = words.isNotEmpty() || kinds.isNotEmpty() || dyes.isNotEmpty() || sets.isNotEmpty() || within > 0 || unsaved

        /** Whether [item] is let in; [you] is where you are in its dimension, null when that has no meaning there; [saved] the blocks with a waypoint ([spot]). */
        fun matches(item: Item, you: Pair<Double, Double>?, saved: Set<Long>): Boolean =
            (kinds.isEmpty() || item.kind in kinds) &&
                (dyes.isEmpty() || item.dye in dyes) &&
                (sets.isEmpty() || item.kind.waypoint && item.set in sets) &&
                (within == 0 || you != null && distance(item, you) <= within) &&
                (!unsaved || !item.kind.waypoint && packXZ(item.x, item.z) !in saved) &&
                words.all { it in item.searched }
    }

    /** The distances offered, in turn. */
    val DISTANCES = listOf(0, 250, 500, 1000, 2000, 4000, 8000)

    var rules = Rules()

    val active: Boolean get() = rules.active

    fun clear() { rules = Rules() }

    /** [set] with [value] added, or taken out if it was in. */
    fun <T> toggled(set: Set<T>, value: T): Set<T> = if (value in set) set - value else set + value

    /** Leaving a world. */
    fun forget() {
        clear()
        waypoints.clear()
        markers.clear()
        items.clear()
        matched.clear()
        verdicts.clear()
        verdictsFor = null
    }

    // ---- what there is ----

    /** What kind of marker [point] is, by its icon/set: train station, shop sign, banner, or generic marker. */
    fun kindOf(point: Markers.Point): Kind = when {
        BlueMapWebMarkersIcons.isStationIcon(point.icon) || BlueMapWebMarkersIntegration.isTrainSet(point.setId, point.set) -> Kind.TRAIN
        WaypointRules.iconName(point) == "shop" -> Kind.SHOP
        dyeOf(point) != null -> Kind.BANNER
        else -> Kind.MARKER
    }

    /** The colour of a banner marker, or the nearest dye colour for a procedural BlueMap Web Markers icon. */
    fun dyeOf(point: Markers.Point): Dye? =
        DYES[WaypointRules.iconName(point)] ?: BlueMapWebMarkersIcons.primaryRgb(point.icon)?.let(::nearestDye)

    private val DYES = Dye.entries.associateBy { it.name.lowercase().replace("_", "") }

    fun itemOf(point: Markers.Point, dimension: String) =
        Item(point.label, point.set, point.blockX, point.blockY, point.blockZ, kindOf(point), dyeOf(point), dimension, point)

    /** Converts an area or train-line [outline] into a filterable [Item]; returns null for world borders. */
    fun itemOf(outline: Markers.Outline, dimension: String): Item? {
        val kind = when (outline.kind) {
            Markers.OutlineKind.AREA -> Kind.AREA
            Markers.OutlineKind.TRAIN_LINE -> Kind.TRAIN
            Markers.OutlineKind.BORDER_OR_OTHER -> return null
        }
        val rgb = (if (outline.fillColour ushr 24 > 0 && kind == Kind.AREA) outline.fillColour else outline.colour) and 0xFFFFFF
        return Item(
            name = outline.label.ifBlank { kind.label },
            set = outline.setLabel,
            x = floor(outline.centerX).toInt(),
            y = null,
            z = floor(outline.centerZ).toInt(),
            kind = kind,
            dye = nearestDye(rgb),
            dimension = dimension,
            outline = outline,
        )
    }

    private class Waypoints(val readAt: Long, val items: List<Item>, val spots: Set<Long>)
    private class Marked(val points: List<Markers.Point>, val outlines: List<Markers.Outline>?, val items: List<Item>)
    private class Items(val points: List<Markers.Point>?, val outlines: List<Markers.Outline>?, val waypoints: Waypoints, val all: List<Item>)
    private class Matched(val from: Items, val stamp: Stamp?, val near: Pair<Int, Int>?, val items: List<Item>)

    private val waypoints = HashMap<String, Waypoints>()
    private val markers = HashMap<String, Marked>()
    private val items = HashMap<String, Items>()
    private val matched = HashMap<String, Matched>()

    /** Your waypoints of [dimension], read from the map again at most once a second. */
    private fun waypointsIn(dimension: String): Waypoints {
        val now = System.currentTimeMillis()
        waypoints[dimension]?.let { if (now - it.readAt in 0 until READ_AGAIN_MS) return it }
        val read = MapMods.adapter?.waypointsIn(dimension).orEmpty()
        return Waypoints(now, read, read.mapTo(HashSet()) { packXZ(it.x, it.z) }).also { waypoints[dimension] = it }
    }

    /** [points] of [dimension] as items, made once for each list BlueMap gives: your waypoints are read far more often. */
    internal fun markersOf(points: List<Markers.Point>, dimension: String): List<Item> {
        markers[dimension]?.let { if (it.points === points && it.outlines == null) return it.items }
        return points.map { itemOf(it, dimension) }.also { markers[dimension] = Marked(points, null, it) }
    }

    private fun markersAndOutlinesOf(points: List<Markers.Point>, outlines: List<Markers.Outline>?, dimension: String): List<Item> {
        markers[dimension]?.let { if (it.points === points && it.outlines === outlines) return it.items }
        val built = ArrayList<Item>(points.size + (outlines?.size ?: 0))
        points.mapTo(built) { itemOf(it, dimension) }
        if (outlines != null && Config.bmWebMarkersEnabled) {
            for (outline in outlines) {
                if (outline.kind == Markers.OutlineKind.AREA && !Config.bmWebMarkersShowAreas) continue
                if (outline.kind == Markers.OutlineKind.TRAIN_LINE && !Config.bmWebMarkersShowTrains) continue
                itemOf(outline, dimension)?.let(built::add)
            }
        }
        return built.also { markers[dimension] = Marked(points, outlines, it) }
    }

    /** Every marker shown and waypoint of yours in [dimension], filter or not. */
    fun all(dimension: String): List<Item> = itemsIn(dimension).all

    private fun itemsIn(dimension: String): Items {
        val snapshot = MapPins.snapshot(dimension)
        val points = snapshot?.points
        val outlines = snapshot?.outlines
        val waypoints = waypointsIn(dimension)
        items[dimension]?.let { if (it.points === points && it.outlines === outlines && it.waypoints === waypoints) return it }
        val markerItems = points?.let { markersAndOutlinesOf(it, outlines, dimension) }.orEmpty()
        return Items(points, outlines, waypoints, markerItems + waypoints.items).also { items[dimension] = it }
    }

    /** What the filter lets in of [dimension], nearest first, by name where you have no distance. */
    fun matching(dimension: String): List<Item> {
        val from = itemsIn(dimension)
        val stamp = stamp(dimension)
        val you = you(dimension)
        val near = you?.let { cell(it.first) to cell(it.second) }
        matched[dimension]?.let { if (it.from === from && it.stamp == stamp && it.near == near) return it.items }
        val rules = rules
        val found = from.all.filter { rules.matches(it, you, from.waypoints.spots) }
            .sortedWith(compareBy({ you?.let { at -> distance(it, at) } ?: 0.0 }, { it.name.lowercase() }))
        matched[dimension] = Matched(from, stamp, near, found)
        return found
    }

    /** The waypoint sets of [dimension], by name. */
    fun setsIn(dimension: String): List<String> =
        (waypointsIn(dimension).items.map { it.set } + rules.sets).distinct().sortedBy { it.lowercase() }

    // ---- what the maps leave out ----

    /** Everything a filtered list is made from besides the list itself: equal stamps, same result. */
    data class Stamp(val rules: Rules, val near: Pair<Int, Int>?, val saved: Set<Long>?)

    /** [Stamp] for [dimension] now, or null with no filter on. Asked for every frame. */
    fun stamp(dimension: String): Stamp? {
        val rules = rules
        if (!rules.active) return null
        val near = if (rules.within > 0) you(dimension)?.let { cell(it.first) to cell(it.second) } else null
        return Stamp(rules, near, if (rules.unsaved) waypointsIn(dimension).spots else null)
    }

    /** [points] of [dimension] that the filter (and BlueMap Web Markers toggles) let in. */
    fun filter(points: List<Markers.Point>, dimension: String): List<Markers.Point> {
        val hideTrains = Config.bmWebMarkersEnabled && !Config.bmWebMarkersShowTrains
        val rules = rules
        if (!rules.active && !hideTrains) return points
        val you = if (rules.active) you(dimension) else null
        val saved = if (rules.unsaved) waypointsIn(dimension).spots else emptySet()
        return points.filter { point ->
            val item = itemOf(point, dimension)
            if (hideTrains && item.kind == Kind.TRAIN) return@filter false
            !rules.active || rules.matches(item, you, saved)
        }
    }

    /**
     * [outlines] of [dimension] allowed by BlueMap Web Markers toggles and the active [rules].
     * World borders ([Markers.OutlineKind.BORDER_OR_OTHER]) are always kept visible.
     */
    fun filterOutlines(outlines: List<Markers.Outline>, dimension: String): List<Markers.Outline> {
        val hideAreas = Config.bmWebMarkersEnabled && !Config.bmWebMarkersShowAreas
        val hideTrains = Config.bmWebMarkersEnabled && !Config.bmWebMarkersShowTrains
        val rules = rules
        if (!rules.active && !hideAreas && !hideTrains) return outlines
        val you = if (rules.within > 0) you(dimension) else null
        val saved = if (rules.unsaved) waypointsIn(dimension).spots else emptySet()
        return outlines.filter { outline ->
            if (hideAreas && outline.kind == Markers.OutlineKind.AREA) return@filter false
            if (hideTrains && outline.kind == Markers.OutlineKind.TRAIN_LINE) return@filter false
            if (!rules.active) return@filter true
            val item = itemOf(outline, dimension) ?: return@filter true
            rules.matches(item, you, saved)
        }
    }

    // Every waypoint is asked about every frame, so the answers are kept until the filter or your
    // place changes, and for a second at most, as a waypoint may be renamed or moved.
    private val verdicts = IdentityHashMap<Any, Boolean>()
    private var verdictsFor: Stamp? = null
    private var verdictsAt = 0L

    /**
     * Whether the map should leave out its own [waypoint], which [item] describes, on the full-screen
     * map or the [minimap] ([Config.filterMinimap]). For the maps' drawing: no filter costs nothing.
     */
    inline fun <T : Any> hidesWaypoint(waypoint: T, minimap: Boolean, item: (T) -> Item?): Boolean {
        if (!active || minimap && !Config.filterMinimap) return false
        return verdict(waypoint) ?: keep(waypoint, item(waypoint))
    }

    @PublishedApi
    internal fun verdict(waypoint: Any): Boolean? {
        val here = here()
        val stamp = Stamp(rules, if (rules.within > 0 && here != null) you(here)?.let { cell(it.first) to cell(it.second) } else null, null)
        val now = System.currentTimeMillis()
        if (stamp != verdictsFor || now - verdictsAt !in 0 until READ_AGAIN_MS) {
            verdicts.clear()
            verdictsFor = stamp
            verdictsAt = now
        }
        return verdicts[waypoint]
    }

    @PublishedApi
    internal fun keep(waypoint: Any, item: Item?): Boolean =
        // One that can't be read is shown: a filter may hide too little, never lose a waypoint.
        (item != null && !rules.matches(item, you(item.dimension), emptySet())).also { verdicts[waypoint] = it }

    // ---- places ----

    private fun here(): String? = MapExposerClient.here()

    /** Where you are in [dimension]'s coordinates: at the Nether's scale from the Overworld and back; null for a dimension yours has no place in. */
    fun you(dimension: String): Pair<Double, Double>? {
        val player = Minecraft.getInstance().player ?: return null
        val scale = scaleBetween(here(), dimension) ?: return null
        return player.x * scale to player.z * scale
    }

    /** What to multiply a place in [from] by for the same place in [to]; null where there is no such place. */
    fun scaleBetween(from: String?, to: String): Double? = when {
        from == to -> 1.0
        from == Config.NETHER && to == Config.OVERWORLD || from == Config.OVERWORLD && to == Config.NETHER ->
            WaypointRules.scaleOf(from) / WaypointRules.scaleOf(to)
        else -> null
    }

    fun distance(item: Item, from: Pair<Double, Double>): Double {
        val dx = item.x + 0.5 - from.first
        val dz = item.z + 0.5 - from.second
        return sqrt(dx * dx + dz * dz)
    }

    /** Your place to the nearest 8 blocks, so walking does not work the filter out again every frame. */
    private fun cell(at: Double) = floor(at / 8).toInt()

    /**
     * [text] as it is compared: small letters, accents and `§` colour codes off, and every kind of
     * apostrophe the same, so "Tom's" finds "Tom´s".
     */
    fun plain(text: String): String {
        val straight = text.replace(COLOUR_CODE, "").replace(QUOTES, "'")
        return Normalizer.normalize(straight, Normalizer.Form.NFKD).replace(ACCENTS, "").lowercase().replace(SPACES, " ").trim()
    }

    private const val READ_AGAIN_MS = 1000L
}
