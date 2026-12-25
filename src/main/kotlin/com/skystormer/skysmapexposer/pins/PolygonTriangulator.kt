package com.skystormer.skysmapexposer.pins

import kotlin.math.abs

/**
 * Pure Kotlin 2D ear-clipping polygon triangulator and centroid helper for rendering filled
 * BlueMap shape/extrude areas cleanly on map overlays (including concave polygons).
 */
object PolygonTriangulator {

    /**
     * Triangulates a closed 2D polygon stored as interleaved `(x, z)` pairs in [points].
     * Returns vertex index triples `(i0, i1, i2, ...)`. Safe against degenerate/self-intersecting
     * polygons (returns an empty array or partial valid triangles rather than looping forever).
     */
    fun triangulate(points: FloatArray): IntArray {
        val rawCount = points.size / 2
        if (rawCount < 3) return IntArray(0)

        // Remove consecutive duplicate vertices (and closing vertex equal to the first)
        val indices = ArrayList<Int>(rawCount)
        for (i in 0 until rawCount) {
            val prev = indices.lastOrNull()
            if (prev == null || !samePoint(points, prev, i)) indices.add(i)
        }
        while (indices.size > 1 && samePoint(points, indices.first(), indices.last())) {
            indices.removeAt(indices.lastIndex)
        }
        if (indices.size < 3) return IntArray(0)
        if (indices.size == 3) return intArrayOf(indices[0], indices[1], indices[2])

        // Ensure counter-clockwise winding for consistent ear orientation
        val area = signedArea(points, indices)
        if (abs(area) < 1e-6) return IntArray(0)
        if (area < 0.0) indices.reverse()

        val result = ArrayList<Int>((indices.size - 2) * 3)
        var guard = indices.size * indices.size + 16
        while (indices.size > 3 && guard-- > 0) {
            var clipped = false
            val n = indices.size
            for (i in 0 until n) {
                val a = indices[(i + n - 1) % n]
                val b = indices[i]
                val c = indices[(i + 1) % n]
                if (!isConvex(points, a, b, c)) continue
                var hasInside = false
                for (j in 0 until n) {
                    val p = indices[j]
                    if (p == a || p == b || p == c) continue
                    if (pointInTriangle(points, p, a, b, c)) {
                        hasInside = true
                        break
                    }
                }
                if (hasInside) continue
                result.add(a)
                result.add(b)
                result.add(c)
                indices.removeAt(i)
                clipped = true
                break
            }
            if (!clipped) break
        }
        if (indices.size == 3) {
            result.add(indices[0])
            result.add(indices[1])
            result.add(indices[2])
        }
        return result.toIntArray()
    }

    /** Computes the geometric center (average of vertices) of [points] as `(x, z)`. */
    fun centroid(points: FloatArray): Pair<Double, Double> {
        val count = points.size / 2
        if (count == 0) return 0.0 to 0.0
        var sumX = 0.0
        var sumZ = 0.0
        for (i in 0 until count) {
            sumX += points[i * 2]
            sumZ += points[i * 2 + 1]
        }
        return (sumX / count) to (sumZ / count)
    }

    private fun samePoint(points: FloatArray, i: Int, j: Int): Boolean {
        val dx = points[i * 2] - points[j * 2]
        val dz = points[i * 2 + 1] - points[j * 2 + 1]
        return dx * dx + dz * dz < 1e-6f
    }

    private fun signedArea(points: FloatArray, indices: List<Int>): Double {
        var sum = 0.0
        val n = indices.size
        for (i in 0 until n) {
            val a = indices[i]
            val b = indices[(i + 1) % n]
            sum += points[a * 2].toDouble() * points[b * 2 + 1].toDouble() -
                points[b * 2].toDouble() * points[a * 2 + 1].toDouble()
        }
        return sum * 0.5
    }

    private fun cross(ax: Double, az: Double, bx: Double, bz: Double, cx: Double, cz: Double): Double =
        (bx - ax) * (cz - az) - (bz - az) * (cx - ax)

    private fun isConvex(points: FloatArray, a: Int, b: Int, c: Int): Boolean =
        cross(
            points[a * 2].toDouble(), points[a * 2 + 1].toDouble(),
            points[b * 2].toDouble(), points[b * 2 + 1].toDouble(),
            points[c * 2].toDouble(), points[c * 2 + 1].toDouble(),
        ) > 1e-9

    private fun pointInTriangle(points: FloatArray, p: Int, a: Int, b: Int, c: Int): Boolean {
        val px = points[p * 2].toDouble()
        val pz = points[p * 2 + 1].toDouble()
        val ax = points[a * 2].toDouble()
        val az = points[a * 2 + 1].toDouble()
        val bx = points[b * 2].toDouble()
        val bz = points[b * 2 + 1].toDouble()
        val cx = points[c * 2].toDouble()
        val cz = points[c * 2 + 1].toDouble()
        val c1 = cross(ax, az, bx, bz, px, pz)
        val c2 = cross(bx, bz, cx, cz, px, pz)
        val c3 = cross(cx, cz, ax, az, px, pz)
        return c1 >= -1e-9 && c2 >= -1e-9 && c3 >= -1e-9
    }
}
