package com.nbp.cobblemon_smartphone.client.smartwatch

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nbp.cobblemon_smartphone.registry.CobblemonSmartphoneSounds
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test

class SmartwatchSoundsTest {
    companion object {
        private const val ASSETS = "/assets/cobblemon_smartphone"

        @BeforeAll
        @JvmStatic
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private fun resource(path: String): ByteArray =
        requireNotNull(javaClass.getResourceAsStream("$ASSETS/$path")) { "missing $path" }.use { it.readBytes() }

    private fun json(path: String): JsonObject = JsonParser.parseString(resource(path).decodeToString()).asJsonObject

    @Test
    fun `every sound has an entry, a mono file and translated subtitles`() {
        val entries = json("sounds.json")
        val languages = listOf("en_us", "pt_br", "zh_cn").associateWith { json("lang/$it.json") }

        assertEquals(CobblemonSmartphoneSounds.all().map { it.location.path }.toSet(), entries.keySet())
        for ((name, value) in entries.entrySet()) {
            val entry = value.asJsonObject
            for (sound in entry.getAsJsonArray("sounds")) {
                val file = resource("sounds/${sound.asString.substringAfter(':')}.ogg")
                // Vorbis identification header: "vorbis", the version (4 bytes), then the channels
                val header = String(file, Charsets.ISO_8859_1).indexOf("\u0001vorbis")
                assertEquals(1, file[header + 11].toInt(), "$name: only mono sounds can be placed in the world")
            }
            val subtitle = entry["subtitle"]?.asString ?: continue
            for ((language, keys) in languages) assertTrue(keys.has(subtitle), "$subtitle in $language")
        }
    }
}
