package com.example.security

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class Point2D(val x: Float, val y: Float)

data class GestureMatchResult(
    val matched: Boolean,
    val score: Double
)

/**
 * Pure Kotlin implementation of the $1 Unistroke Recognizer tuned for
 * orientation-preserving secret gesture matching on a full-screen overlay.
 */
object OneDollarRecognizer {
    private const val NUM_POINTS = 64
    private const val SQUARE_SIZE = 250.0f
    private const val ANGLE_RANGE_RAD = (28.0 * PI / 180.0)
    private const val ANGLE_PRECISION_RAD = (2.0 * PI / 180.0)
    private val PHI = 0.5 * (-1.0 + sqrt(5.0))
    private val DIAGONAL = sqrt((SQUARE_SIZE * SQUARE_SIZE + SQUARE_SIZE * SQUARE_SIZE).toDouble())
    private val HALF_DIAGONAL = 0.5 * DIAGONAL

    const val DEFAULT_THRESHOLD = 0.72
    const val MIN_PATH_LENGTH_PX = 120f
    const val MIN_BOUNDING_SPAN_PX = 56f

    fun isStrokeValid(rawPoints: List<Point2D>): Boolean {
        if (rawPoints.size < 8) return false
        val len = pathLength(rawPoints)
        if (len < MIN_PATH_LENGTH_PX) return false
        val box = boundingBox(rawPoints)
        return max(box.width, box.height) >= MIN_BOUNDING_SPAN_PX
    }

    fun normalizeTemplate(rawPoints: List<Point2D>): List<Point2D> {
        val resampled = resample(rawPoints, NUM_POINTS)
        val scaled = scaleProportionally(resampled, SQUARE_SIZE)
        return translateToOrigin(scaled)
    }

    fun match(
        candidateRawPoints: List<Point2D>,
        savedNormalizedTemplate: List<Point2D>,
        threshold: Double = DEFAULT_THRESHOLD
    ): GestureMatchResult {
        if (!isStrokeValid(candidateRawPoints) || savedNormalizedTemplate.size != NUM_POINTS) {
            return GestureMatchResult(matched = false, score = 0.0)
        }
        val candidate = normalizeTemplate(candidateRawPoints)
        val bestDist = distanceAtBestAngle(
            points = candidate,
            template = savedNormalizedTemplate,
            fromAngle = -ANGLE_RANGE_RAD,
            toAngle = ANGLE_RANGE_RAD,
            threshold = ANGLE_PRECISION_RAD
        )
        val score = (1.0 - (bestDist / HALF_DIAGONAL)).coerceIn(0.0, 1.0)
        return GestureMatchResult(matched = score >= threshold, score = score)
    }

    fun encodePoints(points: List<Point2D>): String {
        val array = JSONArray()
        for (pt in points) {
            val obj = JSONObject()
            obj.put("x", pt.x.toDouble())
            obj.put("y", pt.y.toDouble())
            array.put(obj)
        }
        return array.toString()
    }

    fun decodePoints(json: String?): List<Point2D> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(Point2D(obj.getDouble("x").toFloat(), obj.getDouble("y").toFloat()))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun resample(points: List<Point2D>, n: Int): List<Point2D> {
        if (points.isEmpty()) return emptyList()
        if (points.size == 1) return List(n) { points.first() }
        val working = points.toMutableList()
        val interval = pathLength(working) / (n - 1).toDouble()
        if (interval <= 1e-6) return List(n) { working.first() }

        val newPoints = ArrayList<Point2D>(n)
        newPoints.add(working.first())
        var accumulated = 0.0
        var i = 1
        while (i < working.size) {
            val prev = working[i - 1]
            val curr = working[i]
            val d = distance(prev, curr)
            if (accumulated + d >= interval) {
                val t = ((interval - accumulated) / d).toFloat()
                val q = Point2D(
                    x = prev.x + t * (curr.x - prev.x),
                    y = prev.y + t * (curr.y - prev.y)
                )
                newPoints.add(q)
                working.add(i, q)
                accumulated = 0.0
            } else {
                accumulated += d
            }
            i++
        }
        while (newPoints.size < n) {
            newPoints.add(working.last())
        }
        return if (newPoints.size > n) newPoints.take(n) else newPoints
    }

    private fun scaleProportionally(points: List<Point2D>, targetSize: Float): List<Point2D> {
        val box = boundingBox(points)
        val span = max(box.width, box.height)
        if (span <= 1e-4f) return points
        val scale = targetSize / span
        return points.map { Point2D(it.x * scale, it.y * scale) }
    }

    private fun translateToOrigin(points: List<Point2D>): List<Point2D> {
        val c = centroid(points)
        return points.map { Point2D(it.x - c.x, it.y - c.y) }
    }

    private fun distanceAtBestAngle(
        points: List<Point2D>,
        template: List<Point2D>,
        fromAngle: Double,
        toAngle: Double,
        threshold: Double
    ): Double {
        var a = fromAngle
        var b = toAngle
        var x1 = PHI * a + (1.0 - PHI) * b
        var f1 = distanceAtAngle(points, template, x1)
        var x2 = (1.0 - PHI) * a + PHI * b
        var f2 = distanceAtAngle(points, template, x2)
        while (kotlin.math.abs(b - a) > threshold) {
            if (f1 < f2) {
                b = x2
                x2 = x1
                f2 = f1
                x1 = PHI * a + (1.0 - PHI) * b
                f1 = distanceAtAngle(points, template, x1)
            } else {
                a = x1
                x1 = x2
                f1 = f2
                x2 = (1.0 - PHI) * a + PHI * b
                f2 = distanceAtAngle(points, template, x2)
            }
        }
        return min(f1, f2)
    }

    private fun distanceAtAngle(points: List<Point2D>, template: List<Point2D>, radians: Double): Double {
        val rotated = rotateBy(points, radians)
        return pathDistance(rotated, template)
    }

    private fun rotateBy(points: List<Point2D>, radians: Double): List<Point2D> {
        val c = centroid(points)
        val cosVal = cos(radians).toFloat()
        val sinVal = sin(radians).toFloat()
        return points.map { p ->
            val dx = p.x - c.x
            val dy = p.y - c.y
            Point2D(
                x = dx * cosVal - dy * sinVal + c.x,
                y = dx * sinVal + dy * cosVal + c.y
            )
        }
    }

    private fun pathDistance(a: List<Point2D>, b: List<Point2D>): Double {
        val count = min(a.size, b.size)
        if (count == 0) return Double.MAX_VALUE
        var sum = 0.0
        for (i in 0 until count) {
            sum += distance(a[i], b[i])
        }
        return sum / count
    }

    internal fun pathLength(points: List<Point2D>): Double {
        var total = 0.0
        for (i in 1 until points.size) {
            total += distance(points[i - 1], points[i])
        }
        return total
    }

    private fun distance(p1: Point2D, p2: Point2D): Double {
        return hypot((p2.x - p1.x).toDouble(), (p2.y - p1.y).toDouble())
    }

    private fun centroid(points: List<Point2D>): Point2D {
        if (points.isEmpty()) return Point2D(0f, 0f)
        var sumX = 0f
        var sumY = 0f
        for (p in points) {
            sumX += p.x
            sumY += p.y
        }
        return Point2D(sumX / points.size, sumY / points.size)
    }

    private data class BoundingBox(val width: Float, val height: Float)

    private fun boundingBox(points: List<Point2D>): BoundingBox {
        if (points.isEmpty()) return BoundingBox(0f, 0f)
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (p in points) {
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
        }
        return BoundingBox(maxX - minX, maxY - minY)
    }

    @Suppress("unused")
    private fun indicativeAngle(points: List<Point2D>): Double {
        val c = centroid(points)
        val first = points.first()
        return atan2((c.y - first.y).toDouble(), (c.x - first.x).toDouble())
    }
}
