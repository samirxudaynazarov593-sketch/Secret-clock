package com.example.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class OneDollarRecognizerTest {

    private fun buildZStroke(
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        scale: Float = 1f
    ): List<Point2D> {
        val points = mutableListOf<Point2D>()
        // Top bar: (0,0) -> (200,0)
        for (i in 0..10) {
            points.add(Point2D(offsetX + i * 20f * scale, offsetY))
        }
        // Diagonal: (200,0) -> (0,220)
        for (i in 1..12) {
            val t = i / 12f
            points.add(Point2D(offsetX + (200f * (1f - t)) * scale, offsetY + (220f * t) * scale))
        }
        // Bottom bar: (0,220) -> (200,220)
        for (i in 1..10) {
            points.add(Point2D(offsetX + i * 20f * scale, offsetY + 220f * scale))
        }
        return points
    }

    @Test
    fun `matches scaled and shifted Z gesture`() {
        val saved = OneDollarRecognizer.normalizeTemplate(buildZStroke())
        val candidate = buildZStroke(offsetX = 120f, offsetY = 340f, scale = 1.45f)

        val result = OneDollarRecognizer.match(candidate, saved)
        assertTrue("Expected Z gesture to match (score=${result.score})", result.matched)
    }

    @Test
    fun `rejects straight horizontal line against Z template`() {
        val saved = OneDollarRecognizer.normalizeTemplate(buildZStroke())
        val straightLine = (0..20).map { Point2D(it * 15f, 100f) }

        val result = OneDollarRecognizer.match(straightLine, saved)
        assertFalse("Expected straight line not to match Z (score=${result.score})", result.matched)
    }

    @Test
    fun `rejects circle against Z template`() {
        val saved = OneDollarRecognizer.normalizeTemplate(buildZStroke())
        val circle = (0..36).map { deg ->
            val rad = deg * 10.0 * PI / 180.0
            Point2D((150f + 100f * cos(rad)).toFloat(), (150f + 100f * sin(rad)).toFloat())
        }

        val result = OneDollarRecognizer.match(circle, saved)
        assertFalse("Expected circle not to match Z (score=${result.score})", result.matched)
    }
}
