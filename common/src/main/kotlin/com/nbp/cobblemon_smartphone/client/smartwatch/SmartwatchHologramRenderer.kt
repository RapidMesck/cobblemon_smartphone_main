package com.nbp.cobblemon_smartphone.client.smartwatch

import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexSorting
import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.api.SmartphoneAction
import com.nbp.cobblemon_smartphone.client.smartwatch.HologramWheel.argb
import com.nbp.cobblemon_smartphone.client.smartwatch.HologramWheel.quad
import com.nbp.cobblemon_smartphone.energy.hasEnoughEnergy
import com.nbp.cobblemon_smartphone.theme.SmartphoneAppIconRenderer.mixRgb
import com.nbp.cobblemon_smartphone.theme.SmartphoneTheme
import com.nbp.cobblemon_smartphone.theme.SmartphoneThemeHelper
import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import org.joml.Matrix4f
import org.joml.Vector3f
import org.lwjgl.opengl.GL11
import kotlin.math.ceil

/**
 * Projects the app wheel out of the smartwatch.
 *
 * It is drawn in the HUD pass with the camera of the hand pass: it lines up with the arm, bobs along with
 * it and, coming after the world, keeps its colors and brightness under shader packs.
 */
object SmartwatchHologramRenderer {
    // Wheel plane, in front of the camera (blocks and degrees)
    private val CENTER = Vector3f(0f, 0.13f, -0.78f)

    /** In third person the wheel opens beside the player model, which stays visible with the raised arm. */
    private const val THIRD_PERSON_SHIFT = 0.4f
    private const val UNIT = 0.0034f
    private const val PITCH = -7f
    private const val SWAY = 5f

    // Wheel layout, in wheel units
    private const val LABEL_WIDTH = 68
    private const val LABEL_SCALE = 0.82f

    /** Smallest letters used to keep a long word in one piece. */
    private const val MIN_FIT = 0.75f

    private const val MAX_LINES = 3

    private const val WHITE = 0xFFFFFF
    private const val MINUTES_PER_DAY = 1_440L
    private const val TICKS_PER_DAY = 24_000L
    private const val DAWN_MINUTES = 360L

    private val highlight = WheelHighlight()

    fun render(guiGraphics: GuiGraphics) {
        val frame = SmartwatchArmRenderer.takeFrame()
        val strength = WheelTimeline.hologram(SmartwatchWheel.progress())
        if (strength <= 0f) return
        val theme = SmartwatchWheel.theme ?: SmartphoneThemeHelper.resolveCurrentTheme(SmartwatchWheel.phone)
        highlight.update(SmartwatchWheel.aimedSector.takeIf { SmartwatchWheel.isOpen() })

        guiGraphics.flush()
        RenderSystem.backupProjectionMatrix()
        RenderSystem.setProjectionMatrix(frame?.projection ?: SmartwatchArmRenderer.handProjection(), VertexSorting.DISTANCE_TO_ORIGIN)
        val modelView = RenderSystem.getModelViewStack()
        modelView.pushMatrix()
        modelView.set(frame?.view ?: Matrix4f())
        RenderSystem.applyModelViewMatrix()
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX)
        val pose = guiGraphics.pose()
        pose.pushPose()
        pose.last().pose().identity()

        drawHologram(guiGraphics, theme, frame, strength)

        guiGraphics.flush()
        pose.popPose()
        modelView.popMatrix()
        RenderSystem.applyModelViewMatrix()
        RenderSystem.restoreProjectionMatrix()
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX)
    }

    private fun drawHologram(guiGraphics: GuiGraphics, theme: SmartphoneTheme, frame: SmartwatchArmRenderer.Frame?, strength: Float) {
        val time = Util.getMillis() / 1000f
        val flicker = HologramWheel.flicker(time)
        val glow = HologramPainter.glow(theme)
        val growth = WheelTimeline.easeOut(strength)

        // The wheel grows out of the watch into its place, and leans a little toward the pointer
        val center = wheelCenter()
        val source = frame?.watch?.transformPosition(Vector3f(0f, 0f, frame.screenDepth)) ?: Vector3f(center.x, -0.4f, center.z)
        val position = Vector3f(source).lerp(center, growth)
        val cursor = SmartwatchWheel.cursor
        val wheel = Matrix4f()
            .translate(position)
            .rotateX(Math.toRadians((PITCH - cursor.y * SWAY).toDouble()).toFloat())
            .rotateY(Math.toRadians((-cursor.x * SWAY).toDouble()).toFloat())
            .scale(UNIT * (0.1f + 0.9f * growth))
            .scale(1f, -1f, 1f) // +Y down, as in the GUI

        val pose = guiGraphics.pose()
        if (frame != null) {
            HologramPainter.additive()
            HologramPainter.shapes { HologramWheel.beam(it, frame.watch, frame.screenDepth, wheel, glow, strength * flicker) }
        }

        pose.pushPose()
        pose.mulPose(wheel)
        val palette = HologramPainter.palette(theme, accent = if (SmartwatchWheel.phone != null) glow else theme.colors.danger)
        HologramPainter.wheel(pose, palette, highlight, strength, time)

        if (SmartwatchWheel.phone != null) {
            SmartwatchWheel.slots.forEachIndexed { index, slot -> drawIcon(guiGraphics, theme, slot, index, strength * flicker) }
        }
        drawCenter(guiGraphics, theme, glow, strength)
        pose.popPose()
    }

    private fun wheelCenter(): Vector3f {
        val minecraft = Minecraft.getInstance()
        val player = minecraft.player
        if (player == null || !minecraft.gameRenderer.mainCamera.isDetached) return CENTER
        // Seen from behind, the left arm is on the left; from the front, on the right
        val side = SmartwatchFit.side(SmartwatchWearers.watchArm(player)) * if (minecraft.options.cameraType.isMirrored) 1f else -1f
        return Vector3f(CENTER).add(side * THIRD_PERSON_SHIFT, 0f, 0f)
    }

    // --- Content ---

    private fun drawIcon(guiGraphics: GuiGraphics, theme: SmartphoneTheme, slot: WheelSlot, index: Int, strength: Float) {
        val lit = highlight[index]
        val alpha = HologramWheel.reveal(index, strength)
        val pose = guiGraphics.pose()
        HologramPainter.atSector(pose, index, lit) {
            val action = slot.action
            if (action == null) {
                HologramPainter.emptySlot(pose, theme, if (slot.isFreeFavorite) lit else 0f, alpha)
            } else {
                val visibility = alpha * if (slot.available) 1f else 0.3f
                HologramPainter.app(pose, theme, action, lit, visibility)
                if (slot.available) drawBadge(guiGraphics, theme, action.badgeCount(), HologramPainter.iconSize(lit), visibility)
            }
        }
    }

    private fun drawBadge(guiGraphics: GuiGraphics, theme: SmartphoneTheme, count: Int, iconSize: Float, alpha: Float) {
        if (count <= 0) return
        val font = Minecraft.getInstance().font
        val label = if (count > 99) "99+" else count.toString()
        val pose = guiGraphics.pose()
        pose.pushPose()
        pose.translate(iconSize * 0.3f, -iconSize * 0.36f, 0.3f)
        pose.scale(0.6f, 0.6f, 1f)
        val half = font.width(label) / 2
        guiGraphics.fill(-half - 2, -2, half + 2, 9, argb(theme.colors.danger, alpha))
        pose.translate(0f, 0f, 0.2f)
        drawText(guiGraphics, label, 0f, WHITE, alpha)
        pose.popPose()
    }

    private fun drawCenter(guiGraphics: GuiGraphics, theme: SmartphoneTheme, glow: Int, strength: Float) {
        val pose = guiGraphics.pose()
        pose.pushPose()
        pose.translate(0f, 0f, 1.5f)
        val phone = SmartwatchWheel.phone
        val slot = SmartwatchWheel.aimedSlot
        val action = slot?.action
        val light = mixRgb(glow, WHITE, 0.7f)
        val alert = HologramPainter.alert(theme)
        when {
            phone == null -> drawLines(guiGraphics, listOf(Component.translatable("$KEY.no_signal") to alert), strength)
            slot == null -> drawClock(guiGraphics, light, strength)
            slot.isFreeFavorite -> drawLines(guiGraphics, listOf(Component.translatable("$KEY.add_app") to light), strength)
            action == null -> drawLines(guiGraphics, listOf(Component.translatable("$KEY.empty_slot") to glow), strength)
            else -> drawLines(guiGraphics, listOfNotNull(action.displayName to WHITE, detail(action, slot, glow, alert)), strength)
        }
        drawPageDots(pose, glow, strength)
        pose.popPose()
    }

    private fun detail(action: SmartphoneAction, slot: WheelSlot, glow: Int, alert: Int): Pair<Component, Int>? {
        if (!slot.available) return Component.translatable("$KEY.unavailable") to alert
        val cost = CobblemonSmartphone.config.energy.getCost(action.id)
        if (cost <= 0) return null
        val enough = SmartwatchWheel.phone?.hasEnoughEnergy(cost) ?: false
        return Component.literal("$cost FE") to if (enough) glow else alert
    }

    /** Nothing aimed yet: it is a watch, so it tells the time. */
    private fun drawClock(guiGraphics: GuiGraphics, color: Int, alpha: Float) {
        val dayTime = Minecraft.getInstance().level?.dayTime ?: return
        val minutes = (Math.floorMod(dayTime, TICKS_PER_DAY) * MINUTES_PER_DAY / TICKS_PER_DAY + DAWN_MINUTES) % MINUTES_PER_DAY
        val pose = guiGraphics.pose()
        pose.pushPose()
        pose.scale(1.7f, 1.7f, 1f)
        drawText(guiGraphics, "%02d:%02d".format(minutes / 60, minutes % 60), -4f, color, alpha)
        pose.popPose()
    }

    /** Wrapped lines, centered in the middle of the wheel. */
    private fun drawLines(guiGraphics: GuiGraphics, texts: List<Pair<Component, Int>>, alpha: Float) {
        val font = Minecraft.getInstance().font
        val longestWord = texts.maxOf { (text, _) -> text.string.split(' ').maxOf(font::width) }
        val fit = (LABEL_WIDTH.toFloat() / longestWord.coerceAtLeast(1)).takeIf { it in MIN_FIT..1f } ?: 1f
        val width = ceil(LABEL_WIDTH / fit).toInt()
        val lines = texts.flatMap { (text, color) -> font.split(text, width).take(MAX_LINES).map { it to color } }
        val pose = guiGraphics.pose()
        pose.pushPose()
        pose.scale(LABEL_SCALE * fit, LABEL_SCALE * fit, 1f)
        lines.forEachIndexed { index, (line, color) ->
            val y = (index - lines.size / 2f) * (font.lineHeight + 1)
            if (alpha > MIN_TEXT_ALPHA) {
                pose.pushPose()
                pose.translate(-font.width(line) / 2f, y, 0f)
                guiGraphics.drawString(font, line, 0, 0, argb(color, alpha), false)
                pose.popPose()
            }
        }
        pose.popPose()
    }

    private fun drawText(guiGraphics: GuiGraphics, text: String, y: Float, color: Int, alpha: Float) {
        if (alpha <= MIN_TEXT_ALPHA) return
        val font = Minecraft.getInstance().font
        val pose = guiGraphics.pose()
        pose.pushPose()
        pose.translate(-font.width(text) / 2f, y, 0f)
        guiGraphics.drawString(font, text, 0, 0, argb(color, alpha), false)
        pose.popPose()
    }

    private fun drawPageDots(pose: PoseStack, glow: Int, alpha: Float) {
        val count = SmartwatchWheel.pageCount
        if (count < 2 || SmartwatchWheel.phone == null) return
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        val matrix = pose.last().pose()
        HologramPainter.shapes { buffer ->
            for (index in 0 until count) {
                val x = (index - (count - 1) / 2f) * 5f
                val active = index == SmartwatchWheel.page
                val half = if (active) 1.5f else 1f
                buffer.quad(matrix, x - half, 26f - half, x + half, 26f + half, 0f, argb(if (active) WHITE else glow, (if (active) 1f else 0.6f) * alpha))
            }
        }
    }

    private const val KEY = "cobblemon_smartphone.smartwatch"
    /** The font draws almost transparent colors as opaque ones. */
    private const val MIN_TEXT_ALPHA = 0.02f
}
