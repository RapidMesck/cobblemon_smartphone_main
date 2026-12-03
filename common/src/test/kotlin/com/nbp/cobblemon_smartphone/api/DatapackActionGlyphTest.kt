package com.nbp.cobblemon_smartphone.api

import net.minecraft.resources.ResourceLocation
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DatapackActionGlyphTest {

    @Test
    fun `validateIconFields accepts glyph-only, texture-pair, and combined definitions`() {
        val glyphOnly = DatapackActionDefinition(
            id = "mypack:glyph_only",
            glyph = "mypack:textures/gui/buttons/glyph_only.png",
            commands = listOf("say hi")
        )
        assertNull(DatapackActionLoader.validateIconFields(glyphOnly))

        val texturesOnly = DatapackActionDefinition(
            id = "mypack:tex_only",
            texture = "mypack:textures/gui/buttons/tex.png",
            hoverTexture = "mypack:textures/gui/buttons/tex_hover.png",
            commands = listOf("say hi")
        )
        assertNull(DatapackActionLoader.validateIconFields(texturesOnly))

        val combined = DatapackActionDefinition(
            id = "mypack:combined",
            texture = "mypack:textures/gui/buttons/tex.png",
            hoverTexture = "mypack:textures/gui/buttons/tex_hover.png",
            glyph = "mypack:textures/gui/buttons/tex_glyph.png",
            commands = listOf("say hi")
        )
        assertNull(DatapackActionLoader.validateIconFields(combined))
    }

    @Test
    fun `validateIconFields rejects invalid glyph, invalid textures, or missing icons with accurate reasons`() {
        val invalidGlyph = DatapackActionDefinition(
            id = "mypack:bad_glyph",
            glyph = "INVALID GLYPH!",
            commands = listOf("say hi")
        )
        val badGlyphError = DatapackActionLoader.validateIconFields(invalidGlyph)
        assertNotNull(badGlyphError)
        assertTrue(badGlyphError!!.contains("invalid glyph"))

        val validGlyphBadTexture = DatapackActionDefinition(
            id = "mypack:bad_tex",
            texture = "INVALID TEXTURE!",
            glyph = "mypack:textures/gui/buttons/ok_glyph.png",
            commands = listOf("say hi")
        )
        val badTexError = DatapackActionLoader.validateIconFields(validGlyphBadTexture)
        assertNotNull(badTexError)
        assertTrue(badTexError!!.contains("invalid texture"))
        assertFalse(badTexError.contains("no glyph"))

        val validGlyphBadHover = DatapackActionDefinition(
            id = "mypack:bad_hover",
            hoverTexture = "INVALID HOVER!",
            glyph = "mypack:textures/gui/buttons/ok_glyph.png",
            commands = listOf("say hi")
        )
        val badHoverError = DatapackActionLoader.validateIconFields(validGlyphBadHover)
        assertNotNull(badHoverError)
        assertTrue(badHoverError!!.contains("invalid hover_texture"))
        assertFalse(badHoverError.contains("no glyph"))

        val missingAll = DatapackActionDefinition(
            id = "mypack:missing_all",
            commands = listOf("say hi")
        )
        val missingError = DatapackActionLoader.validateIconFields(missingAll)
        assertNotNull(missingError)
        assertTrue(missingError!!.contains("no glyph"))

        val missingHoverWithoutGlyph = DatapackActionDefinition(
            id = "mypack:missing_hover",
            texture = "mypack:textures/gui/buttons/tex.png",
            commands = listOf("say hi")
        )
        assertNotNull(DatapackActionLoader.validateIconFields(missingHoverWithoutGlyph))
    }

    @Test
    fun `DatapackAction resolves glyph and texture fallbacks properly`() {
        val glyphLoc = ResourceLocation.fromNamespaceAndPath("mypack", "textures/gui/buttons/icon_glyph.png")
        val texLoc = ResourceLocation.fromNamespaceAndPath("mypack", "textures/gui/buttons/icon.png")
        val hoverLoc = ResourceLocation.fromNamespaceAndPath("mypack", "textures/gui/buttons/icon_hover.png")

        val glyphOnlyAction = DatapackAction(
            DatapackActionDefinition(
                id = "mypack:glyph_only",
                glyph = glyphLoc.toString()
            )
        )
        assertEquals(glyphLoc, glyphOnlyAction.glyph)
        assertEquals(glyphLoc, glyphOnlyAction.texture)
        assertEquals(glyphLoc, glyphOnlyAction.hoverTexture)

        val glyphAndTextureAction = DatapackAction(
            DatapackActionDefinition(
                id = "mypack:glyph_and_tex",
                texture = texLoc.toString(),
                glyph = glyphLoc.toString()
            )
        )
        assertEquals(glyphLoc, glyphAndTextureAction.glyph)
        assertEquals(texLoc, glyphAndTextureAction.texture)
        assertEquals(texLoc, glyphAndTextureAction.hoverTexture)

        val texturesOnlyAction = DatapackAction(
            DatapackActionDefinition(
                id = "mypack:tex_only",
                texture = texLoc.toString(),
                hoverTexture = hoverLoc.toString()
            )
        )
        assertNull(texturesOnlyAction.glyph)
        assertEquals(texLoc, texturesOnlyAction.texture)
        assertEquals(hoverLoc, texturesOnlyAction.hoverTexture)
    }
}
