package com.nbp.cobblemon_smartphone.client.ui.hd

import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.geom.Rectangle2D
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Pure Java2D + OpenType `COLR` v0 / `CPAL` v0 color emoji font engine.
 *
 * Loads `assets/cobblemon_smartphone/fonts/emoji.ttf` (bundled Twemoji COLR, or any resource-pack
 * replacement COLR/CPAL font) and rasterizes full-color vector emoji glyphs at any pixel size
 * without relying on OS-specific emoji fonts or native libraries.
 */
object HdColorEmojiFont {

    private const val CLASSPATH_FONT_PATH = "/assets/cobblemon_smartphone/fonts/emoji.ttf"
    private const val FOREGROUND_PALETTE_INDEX = 0xFFFF

    data class ColorLayer(val glyphId: Int, val paletteIndex: Int)

    data class RasterizedEmoji(
        val image: BufferedImage,
        val drawOffsetX: Float,
        val drawOffsetY: Float,
        val advancePx: Float
    )

    private class ParsedColorFont(
        val awtFont: Font,
        val palette: IntArray,
        val colrLayers: HashMap<Int, List<ColorLayer>>,
        val codePointToGlyph: HashMap<Int, Int>
    ) {
        val derivedCache = ConcurrentHashMap<Int, Font>()

        fun fontAt(pixelSize: Int): Font =
            derivedCache.getOrPut(pixelSize.coerceIn(8, 128)) {
                awtFont.deriveFont(Font.PLAIN, pixelSize.coerceIn(8, 128).toFloat())
            }
    }

    @Volatile
    private var activeFont: ParsedColorFont? = null

    @Volatile
    private var attemptedClasspathLoad = false

    fun ensureLoaded() {
        if (activeFont != null || attemptedClasspathLoad) return
        synchronized(this) {
            if (activeFont != null || attemptedClasspathLoad) return
            attemptedClasspathLoad = true
            val stream = HdColorEmojiFont::class.java.getResourceAsStream(CLASSPATH_FONT_PATH)
                ?: Thread.currentThread().contextClassLoader?.getResourceAsStream(CLASSPATH_FONT_PATH.removePrefix("/"))
            if (stream != null) {
                runCatching {
                    stream.use { loadFromBytes(it.readBytes()) }
                }
            }
        }
    }

    fun loadFromBytes(bytes: ByteArray): Boolean {
        return try {
            val parsed = parse(bytes) ?: return false
            activeFont = parsed
            attemptedClasspathLoad = true
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isLoaded(): Boolean {
        ensureLoaded()
        return activeFont != null
    }

    fun glyphCount(): Int {
        ensureLoaded()
        return activeFont?.codePointToGlyph?.size ?: 0
    }

    /**
     * Unicode BMP symbols whose default presentation (UTS #51) is monochrome text rather than
     * color emoji. Keeping them out of [hasColorEmoji] prevents UI glyphs like ▶, ◀, ♂, ♀, ℹ,
     * arrows, and check/cross marks from being hijacked by Twemoji outside (and inside) Social.
     */
    private val TEXT_PRESENTATION_BY_DEFAULT = setOf(
        0x00A9, // ©
        0x00AE, // ®
        0x203C, // ‼
        0x2049, // ⁉
        0x2122, // ™
        0x2139, // ℹ
        0x2194, // ↔
        0x2195, // ↕
        0x2196, // ↖
        0x2197, // ↗
        0x2198, // ↘
        0x2199, // ↙
        0x21A9, // ↩
        0x21AA, // ↪
        0x2328, // ⌨
        0x23CF, // ⏏
        0x24C2, // Ⓜ
        0x25AA, // ▪
        0x25AB, // ▫
        0x25B6, // ▶
        0x25C0, // ◀
        0x25FB, // ◻
        0x25FC, // ◼
        0x2640, // ♀
        0x2642, // ♂
        0x2660, // ♠
        0x2663, // ♣
        0x2665, // ♥
        0x2666, // ♦
        0x267E, // ♾
        0x2699, // ⚙
        0x26A7, // ⚧
        0x2714, // ✔
        0x2716, // ✖
        0x2733, // ✳
        0x2734, // ✴
        0x2747, // ❇
        0x27A1, // ➡
        0x2934, // ⤴
        0x2935, // ⤵
        0x2B05, // ⬅
        0x2B06, // ⬆
        0x2B07, // ⬇
        0x3030, // 〰
        0x303D, // 〽
        0xE50A  // private use glyph in Twemoji
    )

    /** Returns all supported non-ASCII color emoji codepoints sorted ascending. */
    fun allCodePoints(): List<Int> {
        ensureLoaded()
        val keys = activeFont?.codePointToGlyph?.keys ?: return emptyList()
        return keys.filter { it >= 0x80 && it !in TEXT_PRESENTATION_BY_DEFAULT }.sorted()
    }

    fun isVariationSelector(codePoint: Int): Boolean =
        codePoint == 0xFE0F || codePoint == 0xFE0E

    fun hasColorEmoji(codePoint: Int): Boolean {
        if (codePoint < 0x80 || codePoint in TEXT_PRESENTATION_BY_DEFAULT) return false
        ensureLoaded()
        return activeFont?.codePointToGlyph?.containsKey(codePoint) == true
    }

    fun emojiAdvancePx(pixelSize: Int): Float =
        ceil((pixelSize * 1.15f).toDouble()).toFloat()

    /**
     * Rasterizes a single full-color vector emoji glyph at [pixelSize] physical pixels.
     */
    fun rasterize(
        codePoint: Int,
        pixelSize: Int,
        foregroundArgb: Int = 0xFFFFFFFF.toInt()
    ): RasterizedEmoji? {
        ensureLoaded()
        val parsed = activeFont ?: return null
        val baseGlyph = parsed.codePointToGlyph[codePoint] ?: return null
        val layers = parsed.colrLayers[baseGlyph] ?: return null
        if (layers.isEmpty()) return null

        val clampedPx = pixelSize.coerceIn(8, 128)
        val font = parsed.fontAt(clampedPx)
        val frc = HdTextLayout.fontRenderContext

        // Build glyph vectors and compute combined visual bounds
        val vectors = ArrayList<Pair<java.awt.font.GlyphVector, Int>>(layers.size)
        var minX = Double.POSITIVE_INFINITY
        var minY = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var maxY = Double.NEGATIVE_INFINITY

        for (layer in layers) {
            val gv = font.createGlyphVector(frc, intArrayOf(layer.glyphId))
            val vb: Rectangle2D = gv.visualBounds
            if (vb.width > 0.0 && vb.height > 0.0) {
                if (vb.minX < minX) minX = vb.minX
                if (vb.minY < minY) minY = vb.minY
                if (vb.maxX > maxX) maxX = vb.maxX
                if (vb.maxY > maxY) maxY = vb.maxY
            }
            val argb = if (layer.paletteIndex == FOREGROUND_PALETTE_INDEX) {
                foregroundArgb
            } else {
                parsed.palette.getOrElse(layer.paletteIndex) { foregroundArgb }
            }
            vectors.add(gv to argb)
        }

        val advance = emojiAdvancePx(clampedPx)
        if (!minX.isFinite() || !minY.isFinite() || maxX <= minX || maxY <= minY) {
            return null
        }

        val margin = 2
        val bx = floor(minX).toInt()
        val by = floor(minY).toInt()
        val bw = (ceil(maxX).toInt() - bx).coerceAtLeast(1)
        val bh = (ceil(maxY).toInt() - by).coerceAtLeast(1)

        val cellW = bw + margin * 2
        val cellH = bh + margin * 2

        val img = BufferedImage(cellW, cellH, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
            g.font = font
            val drawX = (margin - bx).toFloat()
            val drawY = (margin - by).toFloat()
            for ((gv, argb) in vectors) {
                val a = (argb ushr 24) and 0xFF
                if (a == 0) continue
                val r = (argb ushr 16) and 0xFF
                val gr = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                g.color = Color(r, gr, b, a)
                g.drawGlyphVector(gv, drawX, drawY)
            }
        } finally {
            g.dispose()
        }

        // Center horizontally inside the emoji advance cell
        val centeredOffsetX = ((advance - bw) * 0.5f) - margin
        val drawOffsetY = (by - margin).toFloat()
        return RasterizedEmoji(
            image = img,
            drawOffsetX = centeredOffsetX,
            drawOffsetY = drawOffsetY,
            advancePx = advance
        )
    }

    private fun parse(bytes: ByteArray): ParsedColorFont? {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        if (bytes.size < 12) return null

        val numTables = buf.getShort(4).toInt() and 0xFFFF
        val tables = HashMap<String, Pair<Int, Int>>(numTables)
        for (i in 0 until numTables) {
            val rec = 12 + i * 16
            if (rec + 16 > bytes.size) break
            val tag = String(bytes, rec, 4, Charsets.US_ASCII)
            val offset = buf.getInt(rec + 8)
            val length = buf.getInt(rec + 12)
            tables[tag] = offset to length
        }

        val (colrOff, _) = tables["COLR"] ?: return null
        val (cpalOff, _) = tables["CPAL"] ?: return null
        val (cmapOff, _) = tables["cmap"] ?: return null

        val palette = parseCpal(buf, cpalOff) ?: return null
        val colrLayers = parseColr(buf, colrOff) ?: return null
        val cmapAll = parseCmap(buf, cmapOff)

        // Keep only non-ASCII codepoints that actually have COLR layers
        val emojiMap = HashMap<Int, Int>(colrLayers.size)
        for ((cp, gid) in cmapAll) {
            if (cp >= 0x80 && colrLayers.containsKey(gid)) {
                emojiMap[cp] = gid
            }
        }
        if (emojiMap.isEmpty()) return null

        val awtFont = Font.createFont(Font.TRUETYPE_FONT, ByteArrayInputStream(bytes))
        return ParsedColorFont(awtFont, palette, colrLayers, emojiMap)
    }

    private fun parseCpal(buf: ByteBuffer, off: Int): IntArray? {
        val version = buf.getShort(off).toInt() and 0xFFFF
        if (version != 0 && version != 1) return null
        val numPaletteEntries = buf.getShort(off + 2).toInt() and 0xFFFF
        val numColorRecords = buf.getShort(off + 6).toInt() and 0xFFFF
        val colorRecordsOffset = buf.getInt(off + 8)
        val firstIndex = buf.getShort(off + 12).toInt() and 0xFFFF
        if (numPaletteEntries == 0 || firstIndex + numPaletteEntries > numColorRecords) return null

        val palette = IntArray(numPaletteEntries)
        val base = off + colorRecordsOffset + firstIndex * 4
        for (i in 0 until numPaletteEntries) {
            val p = base + i * 4
            val b = buf.get(p).toInt() and 0xFF
            val g = buf.get(p + 1).toInt() and 0xFF
            val r = buf.get(p + 2).toInt() and 0xFF
            val a = buf.get(p + 3).toInt() and 0xFF
            palette[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        return palette
    }

    private fun parseColr(buf: ByteBuffer, off: Int): HashMap<Int, List<ColorLayer>>? {
        val version = buf.getShort(off).toInt() and 0xFFFF
        if (version != 0 && version != 1) return null
        val numBase = buf.getShort(off + 2).toInt() and 0xFFFF
        val baseOffset = off + buf.getInt(off + 4)
        val layerOffset = off + buf.getInt(off + 8)
        val numLayerRecords = buf.getShort(off + 12).toInt() and 0xFFFF

        val result = HashMap<Int, List<ColorLayer>>(numBase)
        for (i in 0 until numBase) {
            val bRec = baseOffset + i * 6
            val baseGlyphId = buf.getShort(bRec).toInt() and 0xFFFF
            val firstLayer = buf.getShort(bRec + 2).toInt() and 0xFFFF
            val numLayers = buf.getShort(bRec + 4).toInt() and 0xFFFF
            if (firstLayer + numLayers > numLayerRecords) continue
            val list = ArrayList<ColorLayer>(numLayers)
            for (j in 0 until numLayers) {
                val lRec = layerOffset + (firstLayer + j) * 4
                val layerGlyphId = buf.getShort(lRec).toInt() and 0xFFFF
                val palIdx = buf.getShort(lRec + 2).toInt() and 0xFFFF
                list.add(ColorLayer(layerGlyphId, palIdx))
            }
            result[baseGlyphId] = list
        }
        return result
    }

    private fun parseCmap(buf: ByteBuffer, off: Int): HashMap<Int, Int> {
        val map = HashMap<Int, Int>()
        val numTables = buf.getShort(off + 2).toInt() and 0xFFFF
        var format12Offset = -1
        var format4Offset = -1

        for (i in 0 until numTables) {
            val rec = off + 4 + i * 8
            val subOff = off + buf.getInt(rec + 4)
            val format = buf.getShort(subOff).toInt() and 0xFFFF
            if (format == 12 && format12Offset == -1) {
                format12Offset = subOff
            } else if (format == 4 && format4Offset == -1) {
                format4Offset = subOff
            }
        }

        if (format12Offset != -1) {
            val numGroups = buf.getInt(format12Offset + 12)
            for (i in 0 until numGroups) {
                val gOff = format12Offset + 16 + i * 12
                val startChar = buf.getInt(gOff)
                val endChar = buf.getInt(gOff + 4)
                val startGlyph = buf.getInt(gOff + 8)
                val count = (endChar - startChar + 1).coerceAtMost(65536)
                for (k in 0 until count) {
                    map[startChar + k] = startGlyph + k
                }
            }
        }

        if (format4Offset != -1) {
            val segCount = (buf.getShort(format4Offset + 6).toInt() and 0xFFFF) / 2
            val endCodesOff = format4Offset + 14
            val startCodesOff = endCodesOff + segCount * 2 + 2
            val idDeltaOff = startCodesOff + segCount * 2
            val idRangeOff = idDeltaOff + segCount * 2

            for (s in 0 until segCount) {
                val endCode = buf.getShort(endCodesOff + s * 2).toInt() and 0xFFFF
                val startCode = buf.getShort(startCodesOff + s * 2).toInt() and 0xFFFF
                if (startCode == 0xFFFF) break
                val idDelta = buf.getShort(idDeltaOff + s * 2).toInt()
                val rangeOffset = buf.getShort(idRangeOff + s * 2).toInt() and 0xFFFF
                for (c in startCode..endCode) {
                    if (map.containsKey(c)) continue
                    val gid = if (rangeOffset == 0) {
                        (c + idDelta) and 0xFFFF
                    } else {
                        val glyphIdxAddr = idRangeOff + s * 2 + rangeOffset + (c - startCode) * 2
                        val rawGid = buf.getShort(glyphIdxAddr).toInt() and 0xFFFF
                        if (rawGid == 0) 0 else (rawGid + idDelta) and 0xFFFF
                    }
                    if (gid != 0) {
                        map[c] = gid
                    }
                }
            }
        }

        return map
    }
}
