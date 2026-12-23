package com.nbp.cobblemon_smartphone.client.smartwatch

import com.mojang.blaze3d.vertex.VertexConsumer
import com.nbp.cobblemon_smartphone.theme.SmartphoneAppIconRenderer.mixRgb
import net.minecraft.Util
import org.joml.Matrix4f
import org.joml.Vector3f
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Colors of one projection. */
class HologramPalette(val primary: Int, val glow: Int, val body: Int, val accent: Int)

/** Eases each sector of the wheel into and out of its highlight. */
class WheelHighlight {
    private val values = FloatArray(WheelPages.SECTORS)
    private var lastFrame = 0L

    operator fun get(sector: Int): Float = values[sector]

    fun update(aimed: Int?) {
        val now = Util.getMillis()
        val step = 1f - exp(-(now - lastFrame).coerceIn(0, 100) / 45f)
        lastFrame = now
        for (index in values.indices) {
            values[index] += ((if (index == aimed) 1f else 0f) - values[index]) * step
        }
    }
}

/**
 * Shape of the app wheel, shared by the one the player uses ([SmartwatchHologramRenderer]) and the one
 * other players see ([SmartwatchPlayerLayer]).
 *
 * Wheel space has its origin in the center, +X to the right, +Y down and +Z toward whoever wears the watch.
 */
object HologramWheel {
    const val INNER = 38f
    const val OUTER = 84f
    const val ICON_RING = 61f
    const val POP = 4f
    private const val GAP = 1.6f
    private const val DECORATION = 91f

    const val SECTOR_ANGLE = (2 * PI / WheelPages.SECTORS).toFloat()
    private const val CIRCLE = (2 * PI).toFloat()
    private const val WHITE = 0xFFFFFF

    /** Half size of the watch screen, in blocks. */
    private const val SCREEN_HALF_WIDTH = 1.5f / 32f
    private const val SCREEN_HALF_HEIGHT = 2f / 32f

    fun flicker(time: Float): Float = 0.95f + 0.05f * sin(time * 23f) * sin(time * 7.3f)

    /** The sectors light up one after the other, clockwise from the top. */
    fun reveal(index: Int, strength: Float): Float =
        (strength * 1.9f - index * 0.9f / WheelPages.SECTORS).coerceIn(0f, 1f)

    /** Glass panels of the wheel. [opacity] makes them lighter where the wheel doesn't have to be read. */
    fun panels(out: VertexConsumer, matrix: Matrix4f, palette: HologramPalette, highlight: WheelHighlight, strength: Float, opacity: Float = 1f) {
        val base = strength * opacity
        out.disc(matrix, INNER - 3f, 0f, argb(palette.body, 0.8f * base), argb(palette.body, 0.7f * base))
        for (index in 0 until WheelPages.SECTORS) {
            val lit = highlight[index]
            val alpha = reveal(index, strength) * (opacity + (1f - opacity) * lit)
            val pop = lit * POP
            val inside = argb(mixRgb(palette.body, palette.primary, 0.06f + 0.54f * lit), (0.74f + 0.08f * lit) * alpha)
            val outside = argb(mixRgb(palette.body, palette.primary, 0.24f + 0.66f * lit), (0.62f + 0.26f * lit) * alpha)
            out.sector(matrix, index, INNER, OUTER + pop, pop, inside, outside)
        }
    }

    /** Outlines, slow decorative rings and scan lines. */
    fun lines(out: VertexConsumer, matrix: Matrix4f, palette: HologramPalette, highlight: WheelHighlight, strength: Float, time: Float) {
        val accent = palette.accent
        val shine = strength * flicker(time)
        out.band(matrix, 0f, CIRCLE, INNER - 4f, INNER - 3f, 0.2f, argb(accent, 0.55f * shine))
        for (index in 0 until WheelPages.SECTORS) {
            val lit = highlight[index]
            val pop = lit * POP
            val rim = argb(mixRgb(accent, WHITE, 0.6f * lit), (0.5f + 0.5f * lit) * reveal(index, strength) * flicker(time))
            out.sector(matrix, index, OUTER + pop - 1.2f - lit, OUTER + pop, pop + 0.2f, rim, rim)
            out.sector(matrix, index, INNER, INNER + 0.8f + 0.6f * lit, pop + 0.2f, rim, rim)
        }
        for (arc in 0 until 3) {
            val start = time * 0.35f + arc * CIRCLE / 3f
            out.band(matrix, start, start + 1.2f, DECORATION, DECORATION + 1f, 0f, argb(accent, 0.5f * shine))
        }
        for (tick in 0 until 60) {
            val start = -time * 0.12f + tick * CIRCLE / 60f
            val length = if (tick % 5 == 0) 3.5f else 1.5f
            out.band(matrix, start, start + 0.012f, DECORATION + 3f, DECORATION + 3f + length, 0f, argb(accent, 0.35f * shine), 1)
        }
        val spacing = 4f
        var y = -OUTER + (time * 9f) % spacing
        while (y < OUTER) {
            val half = sqrt(OUTER * OUTER - y * y)
            out.quad(matrix, -half, y, half, y + 0.9f, 0.3f, argb(accent, 0.055f * strength))
            y += spacing
        }
    }

    /**
     * The lit watch screen and the cone of light that opens from it to the rim of the wheel.
     *
     * @param watch space of the watch, in blocks
     * @param screenDepth distance from the origin of [watch] to its screen
     */
    fun beam(out: VertexConsumer, watch: Matrix4f, screenDepth: Float, wheel: Matrix4f, glow: Int, alpha: Float) {
        val z = screenDepth + 0.002f
        val screen = argb(glow, 0.55f * alpha)
        out.quad(watch, -SCREEN_HALF_WIDTH, -SCREEN_HALF_HEIGHT, SCREEN_HALF_WIDTH, SCREEN_HALF_HEIGHT, z, screen)

        val steps = 48
        val base = { angle: Float ->
            watch.transformPosition(Vector3f(sin(angle) * SCREEN_HALF_WIDTH * 0.7f, cos(angle) * SCREEN_HALF_HEIGHT * 0.7f, z))
        }
        val rim = { angle: Float -> wheel.transformPosition(Vector3f(sin(angle) * OUTER, -cos(angle) * OUTER, 0f)) }
        for (step in 0 until steps) {
            val from = step * CIRCLE / steps
            val to = (step + 1) * CIRCLE / steps
            val ray = 0.75f + 0.25f * sin(from * 9f + Util.getMillis() / 400f)
            out.vertex(base(from), argb(glow, 0.26f * ray * alpha))
            out.vertex(rim(from), argb(glow, 0.015f * alpha))
            out.vertex(rim(to), argb(glow, 0.015f * alpha))
            out.vertex(base(to), argb(glow, 0.26f * ray * alpha))
        }
    }

    fun argb(rgb: Int, alpha: Float): Int =
        ((alpha.coerceIn(0f, 1f) * 255f).roundToInt() shl 24) or (rgb and WHITE)

    // --- Shapes ---

    private fun VertexConsumer.vertex(point: Vector3f, color: Int) {
        addVertex(point.x, point.y, point.z).setColor(color)
    }

    fun VertexConsumer.quad(matrix: Matrix4f, x0: Float, y0: Float, x1: Float, y1: Float, z: Float, color: Int) {
        addVertex(matrix, x0, y1, z).setColor(color)
        addVertex(matrix, x1, y1, z).setColor(color)
        addVertex(matrix, x1, y0, z).setColor(color)
        addVertex(matrix, x0, y0, z).setColor(color)
    }

    /** Ring segment between two angles, clockwise from the top. */
    private fun VertexConsumer.band(
        matrix: Matrix4f, from: Float, to: Float, inner: Float, outer: Float, z: Float, color: Int,
        steps: Int = ((to - from) * 10f).roundToInt().coerceAtLeast(1)
    ) = band(matrix, { _, t -> from + (to - from) * t }, inner, outer, z, color, color, steps)

    /** One sector of the wheel. The gap to its neighbors has the same width from the center to the rim. */
    private fun VertexConsumer.sector(matrix: Matrix4f, index: Int, inner: Float, outer: Float, z: Float, insideColor: Int, outsideColor: Int) {
        val middle = index * SECTOR_ANGLE
        band(matrix, { radius, t -> middle + (t * 2f - 1f) * (SECTOR_ANGLE / 2f - GAP / 2f / radius) }, inner, outer, z, insideColor, outsideColor, 8)
    }

    private fun VertexConsumer.disc(matrix: Matrix4f, radius: Float, z: Float, centerColor: Int, rimColor: Int) =
        band(matrix, { _, t -> t * CIRCLE }, 0f, radius, z, centerColor, rimColor, 48)

    private fun VertexConsumer.band(
        matrix: Matrix4f, angle: (radius: Float, t: Float) -> Float, inner: Float, outer: Float, z: Float,
        insideColor: Int, outsideColor: Int, steps: Int
    ) {
        fun point(radius: Float, t: Float, color: Int) {
            val a = angle(radius, t)
            addVertex(matrix, sin(a) * radius, -cos(a) * radius, z).setColor(color)
        }
        for (step in 0 until steps) {
            val t0 = step / steps.toFloat()
            val t1 = (step + 1) / steps.toFloat()
            point(inner, t0, insideColor)
            point(outer, t0, outsideColor)
            point(outer, t1, outsideColor)
            point(inner, t1, insideColor)
        }
    }
}
