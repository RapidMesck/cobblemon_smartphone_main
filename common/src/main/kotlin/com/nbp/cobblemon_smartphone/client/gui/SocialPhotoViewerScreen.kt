package com.nbp.cobblemon_smartphone.client.gui

import com.mojang.blaze3d.systems.RenderSystem
import com.nbp.cobblemon_smartphone.client.social.SocialPhotoClient
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.lwjgl.glfw.GLFW
import java.util.UUID
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Fullscreen lightbox photo viewer with smooth scroll-to-zoom, click-and-drag pan, and reset controls.
 */
class SocialPhotoViewerScreen(
    private val photoId: UUID,
    private val fallbackWidth: Int,
    private val fallbackHeight: Int,
    private val returnScreen: Screen
) : Screen(Component.translatable("cobblemon_smartphone.social.photo_viewer_title")) {

    private var zoom = 1.0f
    private var panX = 0f
    private var panY = 0f
    private var dragging = false
    private var didDrag = false
    private var dragStartX = 0.0
    private var dragStartY = 0.0
    private var dragOriginPanX = 0f
    private var dragOriginPanY = 0f

    // Simple button hitboxes computed on render
    private var zoomOutRect = IntArray(4)
    private var resetRect = IntArray(4)
    private var zoomInRect = IntArray(4)
    private var closeRect = IntArray(4)
    private var imageRect = FloatArray(4)

    override fun isPauseScreen(): Boolean = false

    override fun onClose() {
        Minecraft.getInstance().setScreen(returnScreen)
    }

    override fun keyPressed(keyCode: Int, scanCode: Int, modifiers: Int): Boolean {
        return when (keyCode) {
            GLFW.GLFW_KEY_ESCAPE -> {
                onClose()
                true
            }
            GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> {
                setZoom(zoom * 1.25f)
                true
            }
            GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> {
                setZoom(zoom / 1.25f)
                true
            }
            GLFW.GLFW_KEY_0, GLFW.GLFW_KEY_KP_0 -> {
                resetView()
                true
            }
            else -> super.keyPressed(keyCode, scanCode, modifiers)
        }
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        if (scrollY == 0.0) return false
        val factor = if (scrollY > 0) 1.2f else 1f / 1.2f
        val oldZoom = zoom
        val newZoom = (oldZoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        if (newZoom != oldZoom) {
            val ratio = newZoom / oldZoom
            val cx = width * 0.5f
            val cy = height * 0.5f
            // Zoom towards cursor position
            panX = ((mouseX.toFloat() - cx) * (1f - ratio)) + panX * ratio
            panY = ((mouseY.toFloat() - cy) * (1f - ratio)) + panY * ratio
            zoom = newZoom
            clampPan()
        }
        return true
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button)
        val mx = mouseX.toInt()
        val my = mouseY.toInt()
        when {
            hit(closeRect, mx, my) -> {
                onClose()
                return true
            }
            hit(zoomOutRect, mx, my) -> {
                setZoom(zoom / 1.25f)
                return true
            }
            hit(zoomInRect, mx, my) -> {
                setZoom(zoom * 1.25f)
                return true
            }
            hit(resetRect, mx, my) -> {
                resetView()
                return true
            }
        }
        if (mx >= imageRect[0] && mx <= imageRect[0] + imageRect[2] &&
            my >= imageRect[1] && my <= imageRect[1] + imageRect[3]
        ) {
            dragging = true
            didDrag = false
            dragStartX = mouseX
            dragStartY = mouseY
            dragOriginPanX = panX
            dragOriginPanY = panY
            return true
        }
        // Clicking outside the image closes the viewer
        onClose()
        return true
    }

    override fun mouseDragged(mouseX: Double, mouseY: Double, button: Int, dragX: Double, dragY: Double): Boolean {
        if (dragging && button == 0) {
            val dx = (mouseX - dragStartX).toFloat()
            val dy = (mouseY - dragStartY).toFloat()
            if (kotlin.math.abs(dx) > 2f || kotlin.math.abs(dy) > 2f) {
                didDrag = true
            }
            if (zoom > 1.01f) {
                panX = dragOriginPanX + dx
                panY = dragOriginPanY + dy
                clampPan()
            }
            return true
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY)
    }

    override fun mouseReleased(mouseX: Double, mouseY: Double, button: Int): Boolean {
        if (dragging && button == 0) {
            dragging = false
            return true
        }
        return super.mouseReleased(mouseX, mouseY, button)
    }

    private fun setZoom(next: Float) {
        val oldZoom = zoom
        zoom = next.coerceIn(MIN_ZOOM, MAX_ZOOM)
        if (oldZoom > 0f) {
            val ratio = zoom / oldZoom
            panX *= ratio
            panY *= ratio
        }
        clampPan()
    }

    private fun resetView() {
        zoom = 1.0f
        panX = 0f
        panY = 0f
    }

    private fun baseImageSize(): Pair<Float, Float> {
        val dims = SocialPhotoClient.dimensions(photoId)
        val srcW = (dims?.first ?: fallbackWidth).coerceAtLeast(1).toFloat()
        val srcH = (dims?.second ?: fallbackHeight).coerceAtLeast(1).toFloat()
        val maxW = (width - 44f).coerceAtLeast(64f)
        val maxH = (height - 76f).coerceAtLeast(64f)
        val scale = min(maxW / srcW, maxH / srcH)
        return (srcW * scale) to (srcH * scale)
    }

    private fun clampPan() {
        if (zoom <= 1.01f) {
            panX = 0f
            panY = 0f
            return
        }
        val (baseW, baseH) = baseImageSize()
        val drawW = baseW * zoom
        val drawH = baseH * zoom
        val maxPanX = ((drawW - (width - 32f)) * 0.5f).coerceAtLeast(0f)
        val maxPanY = ((drawH - (height - 64f)) * 0.5f).coerceAtLeast(0f)
        panX = panX.coerceIn(-maxPanX, maxPanX)
        panY = panY.coerceIn(-maxPanY, maxPanY)
    }

    override fun render(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        // Dark fullscreen backdrop
        guiGraphics.fill(0, 0, width, height, 0xDF060B14.toInt())

        val tex = SocialPhotoClient.texture(photoId)
        if (tex == null) {
            val msg = Component.translatable("cobblemon_smartphone.social.photo_loading").string
            guiGraphics.drawCenteredString(font, msg, width / 2, height / 2 - 4, 0xFFE5EEFF.toInt())
        } else {
            val (baseW, baseH) = baseImageSize()
            val drawW = baseW * zoom
            val drawH = baseH * zoom
            val drawX = width * 0.5f - drawW * 0.5f + panX
            val drawY = height * 0.5f - drawH * 0.5f + panY
            imageRect = floatArrayOf(drawX, drawY, drawW, drawH)

            // Subtle border frame
            val bx = drawX.roundToInt()
            val by = drawY.roundToInt()
            val bw = drawW.roundToInt().coerceAtLeast(1)
            val bh = drawH.roundToInt().coerceAtLeast(1)
            guiGraphics.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0x66FFFFFF)

            RenderSystem.enableBlend()
            guiGraphics.blit(tex, bx, by, bw, bh, 0f, 0f, 1, 1, 1, 1)
            RenderSystem.disableBlend()
        }

        // Top-right close button (compact)
        val closeLabel = "×"
        val closeW = 14
        val closeH = 13
        closeRect = intArrayOf(width - closeW - 8, 8, closeW, closeH)
        drawControlButton(guiGraphics, closeRect, closeLabel, mouseX, mouseY)

        // Bottom control bar: [ - ] [ 100% ] [ + ]
        val pctLabel = "${(zoom * 100f).roundToInt()}%"
        val pctW = ((font.width(pctLabel) * 0.75f) + 10f).roundToInt().coerceAtLeast(30)
        val btnW = 14
        val barH = 13
        val gap = 3
        val totalBarW = btnW + gap + pctW + gap + btnW
        val barX = (width - totalBarW) / 2
        val barY = height - barH - 18

        zoomOutRect = intArrayOf(barX, barY, btnW, barH)
        resetRect = intArrayOf(barX + btnW + gap, barY, pctW, barH)
        zoomInRect = intArrayOf(barX + btnW + gap + pctW + gap, barY, btnW, barH)

        drawControlButton(guiGraphics, zoomOutRect, "-", mouseX, mouseY)
        drawControlButton(guiGraphics, resetRect, pctLabel, mouseX, mouseY)
        drawControlButton(guiGraphics, zoomInRect, "+", mouseX, mouseY)

        val hint = Component.translatable("cobblemon_smartphone.social.photo_viewer_hint").string
        val hintScale = 0.72f
        val pose = guiGraphics.pose()
        pose.pushPose()
        pose.translate(width * 0.5f, (height - 11).toFloat(), 0f)
        pose.scale(hintScale, hintScale, 1f)
        guiGraphics.drawCenteredString(font, hint, 0, 0, 0xAAB8CBE0.toInt())
        pose.popPose()
    }

    private fun drawControlButton(
        guiGraphics: GuiGraphics,
        rect: IntArray,
        label: String,
        mouseX: Int,
        mouseY: Int
    ) {
        val hovered = hit(rect, mouseX, mouseY)
        val bg = if (hovered) 0xE628456A.toInt() else 0xCC111E31.toInt()
        val border = if (hovered) 0xCC6FB6FF.toInt() else 0x669CB8D8.toInt()
        val x = rect[0]
        val y = rect[1]
        val w = rect[2]
        val h = rect[3]
        guiGraphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, border)
        guiGraphics.fill(x, y, x + w, y + h, bg)
        val textScale = 0.75f
        val pose = guiGraphics.pose()
        pose.pushPose()
        pose.translate(x + w * 0.5f, y + (h - font.lineHeight * textScale) * 0.5f + 0.5f, 0f)
        pose.scale(textScale, textScale, 1f)
        guiGraphics.drawCenteredString(font, label, 0, 0, 0xFFFFFFFF.toInt())
        pose.popPose()
    }

    private fun hit(rect: IntArray, mx: Int, my: Int): Boolean =
        mx >= rect[0] && mx <= rect[0] + rect[2] && my >= rect[1] && my <= rect[1] + rect[3]

    companion object {
        private const val MIN_ZOOM = 1.0f
        private const val MAX_ZOOM = 5.0f
    }
}
