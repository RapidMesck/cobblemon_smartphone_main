package com.nbp.cobblemon_smartphone.theme

import com.cobblemon.mod.common.api.gui.blitk
import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.resources.ResourceLocation
import kotlin.math.roundToInt

/**
 * Renders smartphone app icons. An icon is either:
 * - a finished texture, drawn untouched, or
 * - a dynamic glyph, drawn with Style B theme tinting:
 *   1. Squircle body tinted with theme `headerNavy` + `primary` (semi-transparent glass)
 *   2. Subtle top sheen + inner rim
 *   3. 1px squircle border tinted with theme `primary` (or bright `primaryHover` on hover)
 *   4. Monochrome glyph tinted with theme `textSecondary` + white (pure white on hover)
 *
 * Built-in and external actions use the same system: an action supplies a glyph via
 * [com.nbp.cobblemon_smartphone.api.SmartphoneAction.glyph] (mod API) or the `glyph` field
 * (datapack API). Custom theme `app_icons` / `app_hover_icons` overrides always win and render
 * as finished textures.
 */
object SmartphoneAppIconRenderer {
    val SQUIRCLE_BODY: ResourceLocation = ResourceLocation.fromNamespaceAndPath(
        CobblemonSmartphone.ID,
        "textures/gui/buttons/base/squircle_body.png"
    )
    val SQUIRCLE_SHEEN: ResourceLocation = ResourceLocation.fromNamespaceAndPath(
        CobblemonSmartphone.ID,
        "textures/gui/buttons/base/squircle_sheen.png"
    )
    val SQUIRCLE_BORDER: ResourceLocation = ResourceLocation.fromNamespaceAndPath(
        CobblemonSmartphone.ID,
        "textures/gui/buttons/base/squircle_border.png"
    )

    /** Result of [resolveAppGlyphIcon]. */
    sealed interface ResolvedAppIcon {
        /** A finished icon texture, drawn untouched. */
        data class Texture(val texture: ResourceLocation) : ResolvedAppIcon

        /** A monochrome glyph mask, drawn over the theme-tinted squircle (Style B). */
        data class Glyph(val glyph: ResourceLocation) : ResolvedAppIcon
    }

    data class StyleBPalette(
        val bodyArgb: Int,
        val sheenArgb: Int,
        val borderArgb: Int,
        val glyphArgb: Int
    )

    fun computePalette(colors: SmartphoneThemeColors, hovered: Boolean, alphaScale: Float = 1f): StyleBPalette {
        val navy = colors.headerNavy
        val primary = colors.primary
        val primaryHover = colors.primaryHover
        val textSecondary = colors.textSecondary

        val bodyRgb = mixRgb(navy, primary, if (hovered) 0.28f else 0.14f)
        val bodyAlpha = ((if (hovered) 212 else 188) * alphaScale).roundToInt().coerceIn(0, 255)

        val sheenAlpha = ((if (hovered) 255 else 185) * alphaScale).roundToInt().coerceIn(0, 255)

        val borderRgb = if (hovered) {
            mixRgb(primaryHover, 0xFFFFFF, 0.50f)
        } else {
            mixRgb(navy, primary, 0.55f)
        }
        val borderAlpha = (238 * alphaScale).roundToInt().coerceIn(0, 255)

        val glyphRgb = if (hovered) {
            0xFFFFFF
        } else {
            mixRgb(textSecondary, 0xFFFFFF, 0.35f)
        }
        val glyphAlpha = (255 * alphaScale).roundToInt().coerceIn(0, 255)

        return StyleBPalette(
            bodyArgb = withAlpha(bodyRgb, bodyAlpha),
            sheenArgb = withAlpha(0xFFFFFF, sheenAlpha),
            borderArgb = withAlpha(borderRgb, borderAlpha),
            glyphArgb = withAlpha(glyphRgb, glyphAlpha)
        )
    }

    /**
     * Resolves whether an app icon is a finished texture or a dynamically rendered glyph.
     *
     * - A theme `app_icons` / `app_hover_icons` override for [actionId] → [ResolvedAppIcon.Texture] (the override).
     * - Otherwise, a non-null [glyph] → [ResolvedAppIcon.Glyph].
     * - Otherwise → [ResolvedAppIcon.Texture] of [defaultTexture].
     *
     * @param defaultTexture the action's texture, or its hover texture when [hovered] is true.
     */
    fun resolveAppGlyphIcon(
        theme: SmartphoneTheme,
        actionId: String?,
        defaultTexture: ResourceLocation,
        glyph: ResourceLocation?,
        hovered: Boolean = false
    ): ResolvedAppIcon {
        if (actionId != null) {
            val override = if (glyph != null && defaultTexture == glyph) {
                if (hovered) {
                    theme.appHoverIcons[actionId] ?: theme.appIcons[actionId]
                } else {
                    theme.appIcons[actionId]
                }
            } else if (hovered) {
                if (theme.hasCustomAppHoverIcon(actionId, defaultTexture)) {
                    theme.getAppHoverIcon(actionId, defaultTexture)
                } else {
                    null
                }
            } else if (theme.hasCustomAppIcon(actionId, defaultTexture)) {
                theme.getAppIcon(actionId, defaultTexture)
            } else {
                null
            }
            if (override != null) {
                return ResolvedAppIcon.Texture(override)
            }
        }
        if (glyph != null) return ResolvedAppIcon.Glyph(glyph)
        return ResolvedAppIcon.Texture(defaultTexture)
    }

    fun render(
        guiGraphics: GuiGraphics,
        theme: SmartphoneTheme,
        actionId: String,
        defaultTexture: ResourceLocation,
        defaultHoverTexture: ResourceLocation,
        glyph: ResourceLocation?,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        hovered: Boolean
    ) {
        val resolved = resolveAppGlyphIcon(
            theme = theme,
            actionId = actionId,
            defaultTexture = if (hovered) defaultHoverTexture else defaultTexture,
            glyph = glyph,
            hovered = hovered
        )

        val glyphTexture = when (resolved) {
            is ResolvedAppIcon.Texture -> {
                blitk(
                    matrixStack = guiGraphics.pose(),
                    texture = resolved.texture,
                    x = x,
                    y = y,
                    width = width,
                    height = height
                )
                return
            }
            is ResolvedAppIcon.Glyph -> resolved.glyph
        }

        val palette = computePalette(theme.colors, hovered)
        blitTinted(guiGraphics, SQUIRCLE_BODY, x, y, width, height, palette.bodyArgb)
        blitTinted(guiGraphics, SQUIRCLE_SHEEN, x, y, width, height, palette.sheenArgb)
        blitTinted(guiGraphics, SQUIRCLE_BORDER, x, y, width, height, palette.borderArgb)
        blitTinted(guiGraphics, glyphTexture, x, y, width, height, palette.glyphArgb)
    }

    private fun blitTinted(
        guiGraphics: GuiGraphics,
        texture: ResourceLocation,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        argb: Int
    ) {
        val a = ((argb ushr 24) and 0xFF) / 255f
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        blitk(
            matrixStack = guiGraphics.pose(),
            texture = texture,
            x = x,
            y = y,
            width = width,
            height = height,
            red = r,
            green = g,
            blue = b,
            alpha = a
        )
    }

    internal fun mixRgb(c1: Int, c2: Int, t: Float): Int {
        val clamped = t.coerceIn(0f, 1f)
        val r1 = (c1 ushr 16) and 0xFF
        val g1 = (c1 ushr 8) and 0xFF
        val b1 = c1 and 0xFF
        val r2 = (c2 ushr 16) and 0xFF
        val g2 = (c2 ushr 8) and 0xFF
        val b2 = c2 and 0xFF
        val r = (r1 + (r2 - r1) * clamped).roundToInt().coerceIn(0, 255)
        val g = (g1 + (g2 - g1) * clamped).roundToInt().coerceIn(0, 255)
        val b = (b1 + (b2 - b1) * clamped).roundToInt().coerceIn(0, 255)
        return (r shl 16) or (g shl 8) or b
    }

    private fun withAlpha(rgb: Int, alpha: Int): Int =
        ((alpha and 0xFF) shl 24) or (rgb and 0x00FFFFFF)
}
