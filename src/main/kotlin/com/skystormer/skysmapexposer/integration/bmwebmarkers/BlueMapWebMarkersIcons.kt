package com.skystormer.skysmapexposer.integration.bmwebmarkers

import kotlin.math.sqrt

/**
 * Pure JVM procedural rasterizer for BlueMap Web Markers SVG icons (`poi-icon/<hex>.svg` and
 * `station-icon/<spec>.svg`), because Minecraft cannot render SVGs directly.
 *
 * Outputs 2× supersampled anti-aliased ARGB pixel buffers that match the crisp Stuttgart SSB-style
 * station rings/interchange pills and teardrop map pins shown in the BlueMap web viewer.
 */
object BlueMapWebMarkersIcons {
    private val POI_ICON = Regex("""poi-icon/([0-9a-f]{6})\.svg$""", RegexOption.IGNORE_CASE)
    private val STATION_ICON = Regex("""station-icon/([0-9a-f]{6}(?:-[0-9a-f]{6}){0,7}|none)\.svg$""", RegexOption.IGNORE_CASE)

    fun isPoiIcon(path: String?): Boolean = path != null && POI_ICON.containsMatchIn(path)

    fun isStationIcon(path: String?): Boolean = path != null && STATION_ICON.containsMatchIn(path)

    fun canRender(path: String?): Boolean = isPoiIcon(path) || isStationIcon(path)

    /** Extracts the primary RGB color (0xRRGGBB) from a `poi-icon` or `station-icon` path, or null. */
    fun primaryRgb(path: String?): Int? {
        if (path == null) return null
        POI_ICON.find(path)?.let { return it.groupValues[1].toInt(16) }
        STATION_ICON.find(path)?.let {
            val spec = it.groupValues[1]
            if (spec.equals("none", ignoreCase = true)) return null
            return spec.substringBefore('-').toInt(16)
        }
        return null
    }

    /**
     * Renders [path] into an ARGB pixel buffer (`Pair(width, pixels)` where `height = pixels.size / width`),
     * or null if [path] is not a supported BlueMap Web Markers icon.
     */
    fun renderArgb(path: String): Pair<Int, IntArray>? {
        POI_ICON.find(path)?.let { match ->
            val rgb = match.groupValues[1].toInt(16)
            return renderPoiPin(rgb)
        }
        STATION_ICON.find(path)?.let { match ->
            val spec = match.groupValues[1].lowercase()
            if (spec == "none") return renderStationPlaceholder()
            val colors = spec.split('-').map { it.toInt(16) }
            return if (colors.size == 1) renderSingleStation(colors[0]) else renderInterchangeStation(colors)
        }
        return null
    }

    /** Teardrop POI pin with subtle border, colored body, and white center dot. */
    private fun renderPoiPin(rgb: Int): Pair<Int, IntArray> {
        val w = 24
        val h = 28
        return w to supersample(w, h) { px, py ->
            val cx = 12.0
            val cy = 10.5
            val r = 8.2
            val tipY = 26.5
            // Signed distance approximation to teardrop: upper circle + lower triangle to tip
            val dx = px - cx
            val dy = py - cy
            val distCircle = sqrt(dx * dx + dy * dy) - r
            val inLower = py >= cy && py <= tipY
            val distBody = if (inLower) {
                val t = (py - cy) / (tipY - cy)
                val halfWidth = r * (1.0 - t * 0.92)
                val side = kotlin.math.abs(dx) - halfWidth
                val bottom = py - tipY
                minOf(distCircle, maxOf(side, bottom))
            } else {
                distCircle
            }
            val dotDist = sqrt(dx * dx + dy * dy)
            when {
                dotDist <= 2.9 -> WHITE
                distBody <= 0.0 -> OPAQUE or rgb
                distBody <= 1.7 -> WHITE
                distBody <= 2.6 -> DARK_RING
                else -> 0
            }
        }
    }

    /** Dark circle with white ring and centered "U" glyph for unassigned train stations. */
    private fun renderStationPlaceholder(): Pair<Int, IntArray> {
        val s = 24
        val uMask = arrayOf(
            "##...##",
            "##...##",
            "##...##",
            "##...##",
            "##...##",
            "##...##",
            ".#####.",
            "..###..",
        )
        return s to supersample(s, s) { px, py ->
            val cx = 12.0
            val cy = 12.0
            val d = sqrt((px - cx) * (px - cx) + (py - cy) * (py - cy))
            if (d > 11.2) return@supersample 0
            if (d > 9.3) return@supersample WHITE
            val gx = ((px - 8.5)).toInt()
            val gy = ((py - 8.0)).toInt()
            if (gy in uMask.indices && gx in uMask[gy].indices && uMask[gy][gx] == '#') WHITE
            else 0xFF18181B.toInt()
        }
    }

    /** Single-line station: Stuttgart SSB-style dark outer rim, colored ring, white core. */
    private fun renderSingleStation(rgb: Int): Pair<Int, IntArray> {
        val s = 24
        return s to supersample(s, s) { px, py ->
            val d = sqrt((px - 12.0) * (px - 12.0) + (py - 12.0) * (py - 12.0))
            when {
                d <= 4.6 -> WHITE
                d <= 9.2 -> OPAQUE or rgb
                d <= 11.2 -> DARK_RING
                else -> 0
            }
        }
    }

    /** Multi-line interchange station: white rounded pill with dark border and colored line dots. */
    private fun renderInterchangeStation(colors: List<Int>): Pair<Int, IntArray> {
        val rows = if (colors.size > 4) 2 else 1
        val cols = if (rows == 1) colors.size else (colors.size + 1) / 2
        val dotStep = 10.0
        val dotRadius = 3.8
        val padX = 7.0
        val padY = 6.5
        val w = (padX * 2 + (cols - 1) * dotStep + dotRadius * 2).toInt().coerceAtLeast(24)
        val h = (padY * 2 + (rows - 1) * dotStep + dotRadius * 2).toInt().coerceAtLeast(22)
        val pillRx = (h - 2.0) / 2.0
        val halfW = (w - 2.0) / 2.0
        val halfH = (h - 2.0) / 2.0
        val cx = w / 2.0
        val cy = h / 2.0

        return w to supersample(w, h) { px, py ->
            val sd = roundedRectDistance(px - cx, py - cy, halfW, halfH, pillRx)
            if (sd > 0.0) return@supersample 0
            if (sd > -2.2) return@supersample DARK_RING
            // Check each line dot
            for (i in colors.indices) {
                val r = i / cols
                val c = i % cols
                val rowCount = if (r == rows - 1) colors.size - r * cols else cols
                val rowWidth = (rowCount - 1) * dotStep
                val dx = px - (cx - rowWidth / 2.0 + c * dotStep)
                val dy = py - (cy - (rows - 1) * dotStep / 2.0 + r * dotStep)
                val dist = sqrt(dx * dx + dy * dy)
                if (dist <= dotRadius) return@supersample OPAQUE or colors[i]
                if (dist <= dotRadius + 0.7) return@supersample 0xFFE5E7EB.toInt()
            }
            WHITE
        }
    }

    private fun roundedRectDistance(px: Double, py: Double, halfW: Double, halfH: Double, radius: Double): Double {
        val r = minOf(radius, minOf(halfW, halfH))
        val qx = kotlin.math.abs(px) - (halfW - r)
        val qy = kotlin.math.abs(py) - (halfH - r)
        val outside = sqrt(maxOf(qx, 0.0) * maxOf(qx, 0.0) + maxOf(qy, 0.0) * maxOf(qy, 0.0))
        val inside = minOf(maxOf(qx, qy), 0.0)
        return outside + inside - r
    }

    /** 2×2 supersampling for smooth anti-aliased edges. */
    private inline fun supersample(w: Int, h: Int, sample: (Double, Double) -> Int): IntArray {
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var aSum = 0.0
                var rSum = 0.0
                var gSum = 0.0
                var bSum = 0.0
                for (sy in 0 until 2) {
                    val py = y + (sy + 0.5) / 2.0
                    for (sx in 0 until 2) {
                        val px = x + (sx + 0.5) / 2.0
                        val argb = sample(px, py)
                        val a = (argb ushr 24) / 255.0
                        aSum += a
                        rSum += ((argb shr 16) and 0xFF) * a
                        gSum += ((argb shr 8) and 0xFF) * a
                        bSum += (argb and 0xFF) * a
                    }
                }
                if (aSum <= 0.0) {
                    pixels[y * w + x] = 0
                } else {
                    val a = ((aSum / 4.0) * 255.0 + 0.5).toInt().coerceIn(0, 255)
                    val r = ((rSum / aSum) + 0.5).toInt().coerceIn(0, 255)
                    val g = ((gSum / aSum) + 0.5).toInt().coerceIn(0, 255)
                    val b = ((bSum / aSum) + 0.5).toInt().coerceIn(0, 255)
                    pixels[y * w + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }
        return pixels
    }

    private const val OPAQUE = 0xFF000000.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val DARK_RING = 0xFF111827.toInt()
}
