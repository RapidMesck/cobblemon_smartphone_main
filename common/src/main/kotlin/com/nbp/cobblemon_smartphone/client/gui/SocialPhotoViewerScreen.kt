package com.nbp.cobblemon_smartphone.client.gui

import com.nbp.cobblemon_smartphone.client.social.SocialPhotoClient
import com.nbp.cobblemon_smartphone.client.ui.hd.ButtonNode
import com.nbp.cobblemon_smartphone.client.ui.hd.HdAlign
import com.nbp.cobblemon_smartphone.client.ui.hd.HdBackground
import com.nbp.cobblemon_smartphone.client.ui.hd.HdBounds
import com.nbp.cobblemon_smartphone.client.ui.hd.HdBuilder
import com.nbp.cobblemon_smartphone.client.ui.hd.HdCanvas
import com.nbp.cobblemon_smartphone.client.ui.hd.HdColorSpec
import com.nbp.cobblemon_smartphone.client.ui.hd.HdIconAtlas
import com.nbp.cobblemon_smartphone.client.ui.hd.HdMeasureContext
import com.nbp.cobblemon_smartphone.client.ui.hd.HdNode
import com.nbp.cobblemon_smartphone.client.ui.hd.HdPadding
import com.nbp.cobblemon_smartphone.client.ui.hd.HdPhoneScreen
import com.nbp.cobblemon_smartphone.client.ui.hd.HdRenderContext
import com.nbp.cobblemon_smartphone.client.ui.hd.HdSizeSpec
import com.nbp.cobblemon_smartphone.client.ui.hd.HdStateStore
import com.nbp.cobblemon_smartphone.client.ui.hd.HdTextLayout
import com.nbp.cobblemon_smartphone.item.SmartphoneColor
import com.nbp.cobblemon_smartphone.theme.SmartphoneTheme
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import org.lwjgl.glfw.GLFW
import java.util.UUID
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * In-phone photo viewer styled with [HdPhoneScreen], featuring smooth scroll-to-zoom,
 * double-click zoom, click-and-drag pan, and themed zoom controls.
 */
class SocialPhotoViewerScreen(
    color: SmartphoneColor,
    smartphoneStack: ItemStack? = null,
    private val photoId: UUID,
    private val fallbackWidth: Int,
    private val fallbackHeight: Int,
    private val returnScreen: Screen
) : HdPhoneScreen(
    color = color,
    smartphoneStack = smartphoneStack,
    title = Component.translatable("cobblemon_smartphone.social.photo_viewer_title")
) {

    override val viewportMode: ViewportMode = ViewportMode.Large

    private var zoom = 1.0f
    private var panX = 0f
    private var panY = 0f
    private var dragging = false
    private var dragStartDpX = 0f
    private var dragStartDpY = 0f
    private var dragOriginPanX = 0f
    private var dragOriginPanY = 0f
    private var lastClickTimeMs = 0L
    private var lastClickDpX = 0f
    private var lastClickDpY = 0f
    private var lastViewportBounds: HdBounds = HdBounds.EMPTY

    override fun init() {
        super.init()
        if (minecraft?.connection != null &&
            SocialPhotoClient.texture(photoId) == null &&
            !SocialPhotoClient.isRequested(photoId)
        ) {
            SocialPhotoClient.request(photoId)
        }
    }

    override fun onBackPressed() {
        Minecraft.getInstance().setScreen(returnScreen)
    }

    override fun onClose() {
        onBackPressed()
    }

    override fun keyPressed(keyCode: Int, scanCode: Int, modifiers: Int): Boolean {
        return when (keyCode) {
            GLFW.GLFW_KEY_ESCAPE -> {
                onBackPressed()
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

    override fun buildContent(theme: SmartphoneTheme, builder: HdBuilder) {
        val dims = SocialPhotoClient.dimensions(photoId)
        val srcW = dims?.first ?: fallbackWidth
        val srcH = dims?.second ?: fallbackHeight
        val subtitle = if (srcW > 0 && srcH > 0) "${srcW}×${srcH}" else null

        builder.appHeader(
            title = Component.translatable("cobblemon_smartphone.social.photo_viewer_title").string,
            subtitle = subtitle,
            icon = HdIconAtlas.Icon.IMAGE,
            iconColor = HdColorSpec.Token("primary")
        )

        // Main photo viewport inside the smartphone screen
        builder.column(
            padding = HdPadding.symmetric(horizontal = 7f, vertical = 4f),
            width = HdSizeSpec.Fill,
            height = HdSizeSpec.Weight(1f)
        ) { vb ->
            vb.add(PhotoCanvasNode()) {
                id = "social_photo_canvas"
                width = HdSizeSpec.Fill
                height = HdSizeSpec.Fill
                background = HdBackground(
                    color = HdColorSpec.Token("surface_alt"),
                    radius = 10f,
                    borderWidth = 0.9f,
                    borderColor = HdColorSpec.Token("primary_border"),
                    shadowBlur = 4f,
                    shadowOffsetY = 1.5f,
                    shadowColor = HdColorSpec.Token("shadow")
                )
            }
        }

        // Bottom themed control island: [ - ] [ 100% ] [ + ] + hint
        builder.column(
            padding = HdPadding.only(left = 7f, right = 7f, top = 2f, bottom = 7f),
            width = HdSizeSpec.Fill
        ) { wrap ->
            wrap.column(
                gap = 4f,
                crossAlign = HdAlign.CENTER,
                padding = HdPadding.symmetric(horizontal = 8f, vertical = 6f),
                width = HdSizeSpec.Fill,
                background = HdBackground(
                    color = HdColorSpec.Token("surface"),
                    radius = 11f,
                    borderWidth = 0.85f,
                    borderColor = HdColorSpec.Token("primary_border"),
                    shadowBlur = 5f,
                    shadowOffsetY = 1.5f,
                    shadowColor = HdColorSpec.Token("shadow")
                )
            ) { bar ->
                val pctLabel = "${(zoom * 100f).roundToInt()}%"
                bar.row(
                    gap = 6f,
                    mainAlign = HdAlign.CENTER,
                    crossAlign = HdAlign.CENTER,
                    width = HdSizeSpec.Fill
                ) { controls ->
                    controls.button(
                        label = "-",
                        variant = ButtonNode.Variant.SURFACE,
                        fontSize = 9.5f,
                        radius = 7f,
                        enabled = zoom > MIN_ZOOM + 0.01f,
                        onClick = {
                            playClickSound()
                            setZoom(zoom / 1.25f)
                        }
                    ) {
                        id = "photo_zoom_out"
                        padding = HdPadding.symmetric(horizontal = 4f, vertical = 2f)
                        width = HdSizeSpec.Fixed(26f)
                        height = HdSizeSpec.Fixed(20f)
                    }

                    controls.button(
                        label = pctLabel,
                        variant = if (zoom > MIN_ZOOM + 0.01f) ButtonNode.Variant.PRIMARY else ButtonNode.Variant.SURFACE,
                        fontSize = 8.6f,
                        radius = 7f,
                        onClick = {
                            playClickSound()
                            resetView()
                        }
                    ) {
                        id = "photo_zoom_reset"
                        padding = HdPadding.symmetric(horizontal = 6f, vertical = 2f)
                        width = HdSizeSpec.Fixed(56f)
                        height = HdSizeSpec.Fixed(20f)
                    }

                    controls.button(
                        label = "+",
                        variant = ButtonNode.Variant.SURFACE,
                        fontSize = 9.5f,
                        radius = 7f,
                        enabled = zoom < MAX_ZOOM - 0.01f,
                        onClick = {
                            playClickSound()
                            setZoom(zoom * 1.25f)
                        }
                    ) {
                        id = "photo_zoom_in"
                        padding = HdPadding.symmetric(horizontal = 4f, vertical = 2f)
                        width = HdSizeSpec.Fixed(26f)
                        height = HdSizeSpec.Fixed(20f)
                    }
                }

                bar.text(
                    Component.translatable("cobblemon_smartphone.social.photo_viewer_hint").string,
                    size = 7.4f,
                    color = HdColorSpec.Token("text_dark_muted"),
                    align = HdAlign.CENTER
                ) {
                    width = HdSizeSpec.Fill
                }
            }
        }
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

    private fun zoomTowards(dpX: Float, dpY: Float, targetZoom: Float) {
        val oldZoom = zoom
        val newZoom = targetZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        if (newZoom == oldZoom) return
        val vb = lastViewportBounds
        if (vb.width > 0f && vb.height > 0f) {
            val cx = vb.x + vb.width * 0.5f
            val cy = vb.y + vb.height * 0.5f
            val ratio = newZoom / oldZoom
            panX = ((dpX - cx) * (1f - ratio)) + panX * ratio
            panY = ((dpY - cy) * (1f - ratio)) + panY * ratio
        }
        zoom = newZoom
        clampPan()
    }

    private fun resetView() {
        zoom = 1.0f
        panX = 0f
        panY = 0f
    }

    private fun baseImageSize(availW: Float, availH: Float): Pair<Float, Float> {
        val dims = SocialPhotoClient.dimensions(photoId)
        val srcW = (dims?.first ?: fallbackWidth).coerceAtLeast(1).toFloat()
        val srcH = (dims?.second ?: fallbackHeight).coerceAtLeast(1).toFloat()
        val maxW = (availW - VIEWPORT_INSET * 2f).coerceAtLeast(32f)
        val maxH = (availH - VIEWPORT_INSET * 2f).coerceAtLeast(32f)
        val scale = min(maxW / srcW, maxH / srcH)
        return (srcW * scale) to (srcH * scale)
    }

    private fun clampPan() {
        if (zoom <= 1.01f) {
            panX = 0f
            panY = 0f
            return
        }
        val vb = lastViewportBounds
        if (vb.width <= 0f || vb.height <= 0f) return
        val (baseW, baseH) = baseImageSize(vb.width, vb.height)
        val drawW = baseW * zoom
        val drawH = baseH * zoom
        val maxPanX = ((drawW - (vb.width - VIEWPORT_INSET * 2f)) * 0.5f).coerceAtLeast(0f)
        val maxPanY = ((drawH - (vb.height - VIEWPORT_INSET * 2f)) * 0.5f).coerceAtLeast(0f)
        panX = panX.coerceIn(-maxPanX, maxPanX)
        panY = panY.coerceIn(-maxPanY, maxPanY)
    }

    private inner class PhotoCanvasNode : HdNode() {
        override fun measureContent(
            ctx: HdMeasureContext,
            availContentW: Float,
            availContentH: Float
        ): Pair<Float, Float> = availContentW to availContentH

        override fun renderContent(rc: HdRenderContext) {
            val innerX = bounds.x + 1.5f
            val innerY = bounds.y + 1.5f
            val innerW = (bounds.width - 3f).coerceAtLeast(1f)
            val innerH = (bounds.height - 3f).coerceAtLeast(1f)
            lastViewportBounds = HdBounds(innerX, innerY, innerW, innerH)
            clampPan()

            val tex = SocialPhotoClient.texture(photoId)
            rc.canvas.clipped(innerX, innerY, innerW, innerH) {
                if (tex == null) {
                    val msg = Component.translatable("cobblemon_smartphone.social.photo_loading").string
                    val tw = rc.canvas.measureText(msg, 9.2f, HdTextLayout.Weight.MEDIUM)
                    val th = rc.canvas.lineHeight(9.2f, HdTextLayout.Weight.MEDIUM)
                    rc.canvas.text(
                        msg,
                        innerX + (innerW - tw) * 0.5f,
                        innerY + (innerH - th) * 0.5f,
                        9.2f,
                        rc.colors.textDarkMuted,
                        HdTextLayout.Weight.MEDIUM
                    )
                } else {
                    val (baseW, baseH) = baseImageSize(innerW, innerH)
                    val drawW = baseW * zoom
                    val drawH = baseH * zoom
                    val drawX = innerX + innerW * 0.5f - drawW * 0.5f + panX
                    val drawY = innerY + innerH * 0.5f - drawH * 0.5f + panY

                    rc.canvas.texture(
                        location = tex,
                        x = drawX,
                        y = drawY,
                        w = drawW,
                        h = drawH,
                        radius = if (zoom <= 1.02f) 6f else 0f,
                        borderW = 0.8f,
                        borderColor = rc.colors.primaryBorder,
                        filter = HdCanvas.TextureFilter.LINEAR
                    )
                }
            }
        }

        override fun onScroll(dpX: Float, dpY: Float, deltaY: Double, state: HdStateStore): Boolean {
            if (deltaY == 0.0) return false
            val factor = if (deltaY > 0.0) 1.2f else 1f / 1.2f
            zoomTowards(dpX, dpY, zoom * factor)
            return true
        }

        override fun onMouseDown(dpX: Float, dpY: Float, button: Int, state: HdStateStore): Boolean {
            if (button != 0) return false
            val now = System.currentTimeMillis()
            val isDoubleClick = (now - lastClickTimeMs) <= DOUBLE_CLICK_MS &&
                abs(dpX - lastClickDpX) <= 6f &&
                abs(dpY - lastClickDpY) <= 6f
            lastClickTimeMs = now
            lastClickDpX = dpX
            lastClickDpY = dpY

            if (isDoubleClick) {
                playClickSound()
                if (zoom > MIN_ZOOM + 0.05f) {
                    resetView()
                } else {
                    zoomTowards(dpX, dpY, DOUBLE_CLICK_ZOOM)
                }
                dragging = false
                return true
            }

            dragging = true
            dragStartDpX = dpX
            dragStartDpY = dpY
            dragOriginPanX = panX
            dragOriginPanY = panY
            return true
        }

        override fun onMouseDrag(dpX: Float, dpY: Float, state: HdStateStore): Boolean {
            if (!dragging) return false
            if (zoom > 1.01f) {
                panX = dragOriginPanX + (dpX - dragStartDpX)
                panY = dragOriginPanY + (dpY - dragStartDpY)
                clampPan()
            }
            return true
        }

        override fun onMouseUp(dpX: Float, dpY: Float, button: Int, state: HdStateStore): Boolean {
            if (!dragging || button != 0) return false
            dragging = false
            return true
        }
    }

    companion object {
        private const val MIN_ZOOM = 1.0f
        private const val MAX_ZOOM = 5.0f
        private const val DOUBLE_CLICK_ZOOM = 2.25f
        private const val DOUBLE_CLICK_MS = 280L
        private const val VIEWPORT_INSET = 4f
    }
}
