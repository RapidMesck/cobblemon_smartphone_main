package com.nbp.cobblemon_smartphone.client.social

import com.google.gson.JsonParser
import com.nbp.cobblemon_smartphone.client.ui.hd.HdColorEmojiFont
import com.nbp.cobblemon_smartphone.client.ui.hd.HdStateStore
import com.nbp.cobblemon_smartphone.client.ui.hd.HdTextLayout
import com.nbp.cobblemon_smartphone.client.ui.hd.TextInputNode
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SocialEmoteTest {

    @BeforeEach
    fun setUp() {
        SocialEmoteRegistry.resetForTest(includeBuiltin = true)
        val customManifest = JsonParser.parseString(
            """
            {
              "emotes": [
                {
                  "id": "pikachu_wave",
                  "label": "Pikachu Wave",
                  "category": "custom",
                  "texture": "my_pack:textures/gui/social/emotes/pikachu_wave.png",
                  "aliases": ["pika"],
                  "frames": 4,
                  "frameTimeMs": 100,
                  "scale": 1.2
                }
              ]
            }
            """.trimIndent()
        )
        SocialEmoteRegistry.parseManifestJson(customManifest, defaultNamespace = "my_pack", isCustom = true)
    }

    @AfterEach
    fun tearDown() {
        SocialEmoteRegistry.resetForTest(includeBuiltin = true)
    }

    @Test
    fun `bundled Twemoji COLR font loads and rasterizes full-color vector emojis`() {
        assertTrue(HdColorEmojiFont.isLoaded(), "Bundled Twemoji COLR emoji.ttf should load from classpath")
        assertTrue(HdColorEmojiFont.glyphCount() > 1000, "Twemoji COLR should provide >1000 emoji glyphs")

        // Standard emojis (both SMP U+1F600 / U+1F525 and BMP U+2764) must be recognized
        assertTrue(HdColorEmojiFont.hasColorEmoji(0x1F600)) // 😀
        assertTrue(HdColorEmojiFont.hasColorEmoji(0x1F525)) // 🔥
        assertTrue(HdColorEmojiFont.hasColorEmoji(0x2764))  // ❤

        // ASCII digits and symbols must NOT be hijacked as keycap emojis
        assertFalse(HdColorEmojiFont.hasColorEmoji('0'.code))
        assertFalse(HdColorEmojiFont.hasColorEmoji('#'.code))
        assertFalse(HdColorEmojiFont.hasColorEmoji('A'.code))

        // Text-presentation UI symbols must stay monochrome text, not Twemoji
        assertFalse(HdColorEmojiFont.hasColorEmoji(0x25B6)) // ▶
        assertFalse(HdColorEmojiFont.hasColorEmoji(0x25C0)) // ◀
        assertFalse(HdColorEmojiFont.hasColorEmoji(0x2642)) // ♂
        assertFalse(HdColorEmojiFont.hasColorEmoji(0x2640)) // ♀
        assertFalse(HdColorEmojiFont.hasColorEmoji(0x2139)) // ℹ
        assertFalse(HdColorEmojiFont.hasColorEmoji(0x2714)) // ✔
        assertFalse(HdColorEmojiFont.hasColorEmoji(0x2716)) // ✖
        assertFalse(HdColorEmojiFont.hasColorEmoji(0x00A9)) // ©

        val raster = HdColorEmojiFont.rasterize(0x1F525, 32)
        assertNotNull(raster)
        val img = raster!!.image
        assertTrue(img.width > 8 && img.height > 8)

        // Verify actual non-monochrome colored pixels were drawn from CPAL/COLR layers
        var coloredPixels = 0
        for (y in 0 until img.height) {
            for (x in 0 until img.width) {
                val argb = img.getRGB(x, y)
                val a = (argb ushr 24) and 0xFF
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                if (a > 128 && (r != g || g != b)) {
                    coloredPixels++
                }
            }
        }
        assertTrue(coloredPixels > 20, "Rasterized 🔥 emoji should contain colored pixels")
    }

    @Test
    fun `builtin font emojis insert real unicode while custom image emotes insert shortcodes`() {
        val fire = SocialEmoteRegistry.resolveShortcode(":fire:")
        assertNotNull(fire)
        assertFalse(fire!!.isImageEmote)
        assertEquals("🔥", fire.insertValue)
        assertEquals(fire, SocialEmoteRegistry.resolveShortcode("lit"))

        val pika = SocialEmoteRegistry.resolveShortcode("pika")
        assertNotNull(pika)
        assertTrue(pika!!.isImageEmote)
        assertEquals(":pikachu_wave:", pika.insertValue)
    }

    @Test
    fun `animated custom emote computes vertical strip UV frames`() {
        val pika = SocialEmoteRegistry.resolveShortcode("pika")!!
        assertEquals(0f to 0.25f, pika.currentFrameV(0L))
        assertEquals(0.25f to 0.5f, pika.currentFrameV(100L))
        assertEquals(0.5f to 0.75f, pika.currentFrameV(250L))
        assertEquals(0.75f to 1.0f, pika.currentFrameV(399L))
        assertEquals(0f to 0.25f, pika.currentFrameV(400L))
    }

    @Test
    fun `auto-populates full Twemoji catalog including fruits vegetables and food`() {
        val all = SocialEmoteRegistry.all()
        assertTrue(all.size > 1200, "Expected >1200 emojis from Twemoji font, got ${all.size}")

        val food = SocialEmoteRegistry.byCategory(SocialEmoteRegistry.CATEGORY_FOOD)
        assertTrue(food.size > 80, "Expected >80 food/fruit/vegetable emojis, got ${food.size}")

        val foodGlyphs = food.mapNotNull { it.glyph }.toSet()
        for (expected in listOf("🍎", "🍌", "🥑", "🥦", "🥕", "🍓", "🍅", "🌽", "🍆", "🍕")) {
            assertTrue(expected in foodGlyphs, "Expected $expected in food category")
        }

        // Auto-generated Unicode names are searchable (e.g. U+1F345 TOMATO, U+1F346 AUBERGINE)
        assertTrue(SocialEmoteRegistry.search("tomato").any { it.glyph == "🍅" })
        assertTrue(SocialEmoteRegistry.search("aubergine").any { it.glyph == "🍆" })
    }

    @Test
    fun `search filters font emojis and custom emotes by id label alias and category`() {
        assertEquals(listOf("pikachu_wave"), SocialEmoteRegistry.search("pika").map { it.id })
        assertTrue(SocialEmoteRegistry.search("happy").any { it.id == "grinning" })
        assertTrue(SocialEmoteRegistry.search("fire", SocialEmoteRegistry.CATEGORY_SYMBOLS).any { it.id == "fire" })
        assertTrue(SocialEmoteRegistry.search("pika", SocialEmoteRegistry.CATEGORY_FACES).isEmpty())
    }

    @Test
    fun `parseSocialSpans resolves font shortcodes to unicode and custom shortcodes to image spans`() {
        val spans = HdTextLayout.parseSocialSpans("Hey @Ash :fire: :pika: #shiny :unknown: 12:30")
        val kinds = spans.map { it.kind }
        assertTrue(HdTextLayout.StyledSpan.Kind.MENTION in kinds)
        assertTrue(HdTextLayout.StyledSpan.Kind.HASHTAG in kinds)

        val imageEmotes = spans.filter { it.kind == HdTextLayout.StyledSpan.Kind.EMOTE }
        assertEquals(listOf("pikachu_wave"), imageEmotes.map { it.emote?.id })

        val plainJoined = spans.filter { it.kind == HdTextLayout.StyledSpan.Kind.PLAIN }.joinToString("") { it.text }
        assertTrue(plainJoined.contains("🔥"), "Built-in :fire: shortcode should resolve to Unicode 🔥")
        assertTrue(plainJoined.contains(":unknown:"))
        assertTrue(plainJoined.contains("12:30"))
    }

    @Test
    fun `wrapSocialText keeps consecutive custom emotes separate and wraps cleanly`() {
        val lines = HdTextLayout.wrapSocialText(":pika::pika::pika::pika:", maxWidthDp = 30f, fontSizeDp = 10f, viewportScale = 1f)
        assertTrue(lines.size >= 2)
        val allEmotes = lines.flatMap { it.spans }.filter { it.kind == HdTextLayout.StyledSpan.Kind.EMOTE }
        assertEquals(4, allEmotes.size)
    }

    @Test
    fun `truncateSocialSpansDp preserves emotes and appends ellipsis when overflowing`() {
        val spans = HdTextLayout.parseSocialSpans(":pika: Hello world this is a long preview :fire:")
        val truncated = HdTextLayout.truncateSocialSpansDp(
            spans = spans,
            maxWidthDp = 50f,
            fontSizeDp = 9f,
            baseWeight = HdTextLayout.Weight.REGULAR,
            viewportScale = 1f
        )
        assertEquals(HdTextLayout.StyledSpan.Kind.EMOTE, truncated.spans.first().kind)
        assertTrue(truncated.plainText.endsWith("…"))
    }

    @Test
    fun `text input insertText inserts unicode emoji or shortcode at cursor and respects maxLength`() {
        val st = HdStateStore.TextInputState(text = "Hello world", cursor = 5)
        assertTrue(st.insertText(" 🔥", maxLength = 30))
        assertEquals("Hello 🔥 world", st.text)

        // Replace selection ("world") with ":pikachu_wave:"
        val worldStart = st.text.indexOf("world")
        st.selectionAnchor = worldStart
        st.cursor = st.text.length
        assertTrue(st.insertText(":pikachu_wave:", maxLength = 30))
        assertEquals("Hello 🔥 :pikachu_wave:", st.text)
        assertNull(st.selectionAnchor)

        // Overflow rejected cleanly without cutting shortcode in half
        assertFalse(st.insertText(":pikachu_wave:", maxLength = 25))
    }

    @Test
    fun `text input editing never splits UTF-16 surrogate pairs or variation selectors`() {
        val st = HdStateStore.TextInputState(text = "A🔥❤️B", cursor = "A🔥❤️B".length)

        // Move left across 'B', then across '❤️' (2 chars), then across '🔥' (2 chars)
        TextInputNode.moveCursor(st, -1, shift = false, wholeWord = false)
        assertEquals("A🔥❤️".length, st.cursor)
        TextInputNode.moveCursor(st, -1, shift = false, wholeWord = false)
        assertEquals("A🔥".length, st.cursor)
        TextInputNode.moveCursor(st, -1, shift = false, wholeWord = false)
        assertEquals(1, st.cursor)

        // Move right back across '🔥' and delete '❤️' forward in one keypress
        TextInputNode.moveCursor(st, 1, shift = false, wholeWord = false)
        assertEquals("A🔥".length, st.cursor)
        assertTrue(TextInputNode.deleteForward(st))
        assertEquals("A🔥B", st.text)

        // Backspace deletes entire '🔥' (both surrogates) in one keypress
        assertTrue(TextInputNode.backspace(st))
        assertEquals("AB", st.text)
        assertEquals(1, st.cursor)

        // Clipping paste at maxLength never leaves an unpaired high surrogate
        val clipState = HdStateStore.TextInputState(text = "AB", cursor = 2)
        TextInputNode.insertText(clipState, "🔥🍎", maxLength = 3)
        assertEquals("AB", clipState.text) // 1 char left cannot fit 2-char surrogate pair
        TextInputNode.insertText(clipState, "🔥🍎", maxLength = 4)
        assertEquals("AB🔥", clipState.text)

        // Wrapping & click hit-testing never land on a low surrogate
        val emojiLine = "🍎🍌🥑🥦🥕🍓🍅🌽"
        val wrapped = TextInputNode.wrapWithIndices(emojiLine, maxWidthDp = 30f, fontSizeDp = 10f, viewportScale = 1f)
        assertTrue(wrapped.size >= 2)
        for (line in wrapped) {
            if (line.startIdx < emojiLine.length) {
                assertFalse(Character.isLowSurrogate(emojiLine[line.startIdx]))
            }
            if (line.endIdx < emojiLine.length) {
                assertFalse(Character.isLowSurrogate(emojiLine[line.endIdx]))
            }
        }
        for (x in 0..100 step 5) {
            val idx = TextInputNode.findCursorIndexAtX(emojiLine, x.toFloat(), 10f, 1f)
            if (idx < emojiLine.length) {
                assertFalse(Character.isLowSurrogate(emojiLine[idx]))
            }
        }
    }

    @Test
    fun `corrupted emoji font bytes fail gracefully without crashing or clearing active font`() {
        assertTrue(HdColorEmojiFont.isLoaded())
        assertFalse(HdColorEmojiFont.loadFromBytes(ByteArray(0)))
        assertFalse(HdColorEmojiFont.loadFromBytes("not a valid ttf file".toByteArray()))
        assertTrue(HdColorEmojiFont.isLoaded(), "Active bundled font should remain intact after bad load")
    }
}
