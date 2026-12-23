package com.nbp.cobblemon_smartphone.client.smartwatch

import com.cobblemon.mod.common.api.gui.blitk
import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.BufferUploader
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexFormat
import com.nbp.cobblemon_smartphone.api.SmartphoneAction
import com.nbp.cobblemon_smartphone.client.smartwatch.HologramWheel.argb
import com.nbp.cobblemon_smartphone.client.smartwatch.HologramWheel.quad
import com.nbp.cobblemon_smartphone.theme.SmartphoneAppIconRenderer
import com.nbp.cobblemon_smartphone.theme.SmartphoneAppIconRenderer.ResolvedAppIcon
import com.nbp.cobblemon_smartphone.theme.SmartphoneAppIconRenderer.mixRgb
import com.nbp.cobblemon_smartphone.theme.SmartphoneTheme
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.resources.ResourceLocation
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws the pieces of the app wheel right away, in the current pose. Used by the hologram of the watch and
 * by the favorites editor of the smartphone, which look the same.
 */
object HologramPainter {
    private const val ICON_SIZE = 34f
    /** Glyph textures have more margin than the finished icons. */
    private const val GLYPH_ZOOM = 1.15f
    private const val WHITE = 0xFFFFFF

    fun glow(theme: SmartphoneTheme): Int = mixRgb(theme.colors.primary, WHITE, 0.3f)

    /** The danger color is meant for light screens; on the dark hologram it needs to be brighter. */
    fun alert(theme: SmartphoneTheme): Int = mixRgb(theme.colors.danger, WHITE, 0.4f)

    fun palette(theme: SmartphoneTheme, accent: Int = glow(theme)) = HologramPalette(
        primary = theme.colors.primary,
        glow = glow(theme),
        body = mixRgb(theme.colors.headerNavy, 0x000000, 0.35f),
        accent = accent
    )

    fun wheel(pose: PoseStack, palette: HologramPalette, highlight: WheelHighlight, strength: Float, time: Float) {
        val matrix = pose.last().pose()
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        shapes { HologramWheel.panels(it, matrix, palette, highlight, strength) }
        additive()
        shapes { HologramWheel.lines(it, matrix, palette, highlight, strength, time) }
        RenderSystem.defaultBlendFunc()
    }

    /** Runs [draw] at the place of the app of a sector, which moves out as it lights up. */
    inline fun atSector(pose: PoseStack, sector: Int, lit: Float, draw: () -> Unit) {
        val angle = sector * HologramWheel.SECTOR_ANGLE
        val radius = HologramWheel.ICON_RING + lit * HologramWheel.POP
        pose.pushPose()
        pose.translate(sin(angle) * radius, -cos(angle) * radius, 1f + lit * HologramWheel.POP)
        draw()
        pose.popPose()
    }

    fun iconSize(lit: Float): Float = ICON_SIZE * (1f + 0.12f * lit)

    fun app(pose: PoseStack, theme: SmartphoneTheme, action: SmartphoneAction, lit: Float, alpha: Float) {
        val size = iconSize(lit)
        when (val icon = SmartphoneAppIconRenderer.resolveAppGlyphIcon(theme, action.id, action.texture, action.glyph)) {
            is ResolvedAppIcon.Glyph -> {
                val tint = mixRgb(mixRgb(theme.colors.primary, WHITE, 0.6f), WHITE, lit)
                blit(pose, icon.glyph, size * GLYPH_ZOOM, tint, alpha)
            }
            is ResolvedAppIcon.Texture -> blit(pose, icon.texture, size, WHITE, alpha)
        }
    }

    /** Small plus sign of a slot without an app. */
    fun emptySlot(pose: PoseStack, theme: SmartphoneTheme, lit: Float, alpha: Float) {
        val matrix = pose.last().pose()
        val color = argb(mixRgb(theme.colors.primary, WHITE, lit), (0.35f + 0.65f * lit) * alpha)
        additive()
        shapes { buffer ->
            buffer.quad(matrix, -3f, -0.5f, 3f, 0.5f, 0f, color)
            buffer.quad(matrix, -0.5f, -3f, 0.5f, -0.5f, 0f, color)
            buffer.quad(matrix, -0.5f, 0.5f, 0.5f, 3f, 0f, color)
        }
        RenderSystem.defaultBlendFunc()
    }

    fun additive() {
        RenderSystem.enableBlend()
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE)
    }

    /** Light has no thickness: shapes are layered in drawing order and never hide each other by depth. */
    fun shapes(build: (BufferBuilder) -> Unit) {
        RenderSystem.disableDepthTest()
        RenderSystem.disableCull()
        RenderSystem.setShader(GameRenderer::getPositionColorShader)
        val buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR)
        build(buffer)
        buffer.build()?.let(BufferUploader::drawWithShader)
        RenderSystem.enableCull()
    }

    private fun blit(pose: PoseStack, texture: ResourceLocation, size: Float, rgb: Int, alpha: Float) {
        RenderSystem.disableDepthTest()
        blitk(
            matrixStack = pose, texture = texture,
            x = -size / 2f, y = -size / 2f, width = size, height = size,
            red = ((rgb shr 16) and 0xFF) / 255f, green = ((rgb shr 8) and 0xFF) / 255f, blue = (rgb and 0xFF) / 255f,
            alpha = alpha
        )
    }
}
