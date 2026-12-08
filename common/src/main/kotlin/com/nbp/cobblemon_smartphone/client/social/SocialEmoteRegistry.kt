package com.nbp.cobblemon_smartphone.client.social

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.mojang.blaze3d.platform.NativeImage
import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.client.ui.hd.HdColorEmojiFont
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.resources.ResourceManager
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Definition of a social emoji (rendered from the bundled Twemoji COLR font via [glyph])
 * or a custom emote (rendered from a static or animated [texture]).
 */
data class SocialEmote(
    val id: String,
    val label: String,
    val category: String,
    val glyph: String? = null,
    val texture: ResourceLocation? = null,
    val aliases: List<String> = emptyList(),
    val unicode: List<String> = emptyList(),
    val frames: Int = 1,
    val frameTimeMs: Long = 120L,
    val scale: Float = 1.0f,
    val custom: Boolean = false
) {
    val shortcode: String get() = ":$id:"

    /** True when this entry renders from a custom image/sprite texture instead of the emoji font. */
    val isImageEmote: Boolean get() = texture != null

    /** Text inserted when the user clicks this emote in the picker. */
    val insertValue: String get() = if (texture != null) shortcode else (glyph ?: shortcode)

    fun currentFrameV(nowMs: Long = System.currentTimeMillis()): Pair<Float, Float> {
        if (frames <= 1) return 0f to 1f
        val safeTime = frameTimeMs.coerceAtLeast(20L)
        val idx = ((nowMs / safeTime) % frames.toLong()).toInt()
        val step = 1f / frames.toFloat()
        return (idx * step) to ((idx + 1) * step)
    }
}

/**
 * Client-side registry of standard Unicode font emojis (rendered via Twemoji COLR `emoji.ttf`)
 * and custom image/animated emotes.
 *
 * Custom emotes can be added in three ways:
 * 1. Resource pack JSON manifest: `assets/<namespace>/social_emotes/<pack>.json`
 * 2. Resource pack PNG auto-discovery: `assets/<namespace>/textures/gui/social/emotes/<name>.png`
 * 3. Local config folder: `config/cobblemon_smartphone/emotes/<name>.png` (with optional `<name>.json` sidecar)
 */
object SocialEmoteRegistry {

    const val CATEGORY_ALL = "all"
    const val CATEGORY_FACES = "faces"
    const val CATEGORY_FOOD = "food"
    const val CATEGORY_NATURE = "nature"
    const val CATEGORY_ACTIVITIES = "activities"
    const val CATEGORY_OBJECTS = "objects"
    const val CATEGORY_SYMBOLS = "symbols"
    const val CATEGORY_CUSTOM = "custom"

    private val PREFERRED_CATEGORY_ORDER = listOf(
        CATEGORY_FACES,
        CATEGORY_FOOD,
        CATEGORY_NATURE,
        CATEGORY_ACTIVITIES,
        CATEGORY_OBJECTS,
        CATEGORY_SYMBOLS,
        CATEGORY_CUSTOM
    )

    private val VALID_ID_REGEX = Regex("^[a-z0-9_+-]{1,32}$")

    private val orderedEmotes = LinkedHashMap<String, SocialEmote>()
    private val lookupByKey = HashMap<String, SocialEmote>()
    private val unicodeByFirstChar = HashMap<Char, MutableList<Pair<String, SocialEmote>>>()
    private val dynamicTextures = HashMap<ResourceLocation, DynamicTexture>()

    @Volatile
    private var lastResourceManager: ResourceManager? = null

    init {
        registerBuiltinFontEmojis()
        rebuildIndices()
    }

    fun ensureLoaded(resourceManager: ResourceManager) {
        if (lastResourceManager !== resourceManager) {
            reload(resourceManager)
        }
    }

    fun reload(resourceManager: ResourceManager) {
        lastResourceManager = resourceManager
        clearDynamicTextures()
        orderedEmotes.clear()
        lookupByKey.clear()
        unicodeByFirstChar.clear()

        // 1. Standard Unicode font emojis (rendered via bundled Twemoji COLR emoji.ttf)
        registerBuiltinFontEmojis()

        // 2. Load custom resource pack JSON manifests
        val manifests = resourceManager.listResources("social_emotes") { it.path.endsWith(".json") }
        for ((loc, resource) in manifests.entries.sortedBy { it.key.toString() }) {
            runCatching {
                resource.open().use { stream ->
                    val json = JsonParser.parseReader(InputStreamReader(stream, StandardCharsets.UTF_8))
                    parseManifestJson(json, defaultNamespace = loc.namespace, isCustom = true)
                }
            }.onFailure { err ->
                CobblemonSmartphone.LOGGER.warn("Failed to load social emote manifest {}: {}", loc, err.message)
            }
        }

        // 3. Auto-discover loose PNGs in assets/<ns>/textures/gui/social/emotes/*.png
        val pngResources = resourceManager.listResources("textures/gui/social/emotes") { it.path.endsWith(".png") }
        for (loc in pngResources.keys.sortedBy { it.toString() }) {
            val fileName = loc.path.substringAfterLast('/')
            val stem = sanitizeId(fileName.substringBeforeLast('.')) ?: continue
            if (orderedEmotes[stem]?.isImageEmote == true) continue
            register(
                SocialEmote(
                    id = stem,
                    label = humanizeId(stem),
                    category = CATEGORY_CUSTOM,
                    texture = loc,
                    custom = true
                )
            )
        }

        // 4. Load local config folder custom emotes (config/cobblemon_smartphone/emotes/*.png)
        loadLocalConfigEmotes()

        rebuildIndices()
    }

    private fun registerBuiltinFontEmojis() {
        val registeredCodePoints = HashSet<Int>()

        fun add(id: String, glyph: String, label: String, category: String, vararg aliases: String) {
            if (glyph.isNotEmpty()) {
                registeredCodePoints.add(glyph.codePointAt(0))
            }
            register(
                SocialEmote(
                    id = id,
                    label = label,
                    category = category,
                    glyph = glyph,
                    aliases = aliases.toList(),
                    custom = false
                )
            )
        }

        // Popular curated emojis first (nice shortcodes & aliases)
        add("grinning", "😀", "Grinning", CATEGORY_FACES, "smile", "happy")
        add("grin", "😁", "Beaming", CATEGORY_FACES)
        add("joy", "😂", "Tears of Joy", CATEGORY_FACES, "laugh", "lol")
        add("rofl", "🤣", "ROFL", CATEGORY_FACES)
        add("blush", "😊", "Blush", CATEGORY_FACES)
        add("innocent", "😇", "Innocent", CATEGORY_FACES, "angel")
        add("wink", "😉", "Wink", CATEGORY_FACES)
        add("heart_eyes", "😍", "Heart Eyes", CATEGORY_FACES, "love")
        add("smiling_hearts", "🥰", "In Love", CATEGORY_FACES)
        add("kissing", "😘", "Blowing Kiss", CATEGORY_FACES)
        add("yum", "😋", "Yum", CATEGORY_FACES)
        add("sunglasses", "😎", "Cool", CATEGORY_FACES, "cool")
        add("star_struck", "🤩", "Star-Struck", CATEGORY_FACES)
        add("partying", "🥳", "Partying", CATEGORY_FACES, "party")
        add("thinking", "🤔", "Thinking", CATEGORY_FACES, "hmm")
        add("sweat_smile", "😅", "Sweat Smile", CATEGORY_FACES, "sweat")
        add("sleepy", "😴", "Sleeping", CATEGORY_FACES, "zzz")
        add("astonished", "😲", "Astonished", CATEGORY_FACES, "surprised", "wow")
        add("scream", "😱", "Scream", CATEGORY_FACES, "omg")
        add("cry", "😢", "Crying", CATEGORY_FACES, "sad")
        add("sob", "😭", "Sobbing", CATEGORY_FACES)
        add("angry", "😡", "Angry", CATEGORY_FACES, "mad")
        add("skull", "💀", "Skull", CATEGORY_FACES, "dead")
        add("thumbsup", "👍", "Thumbs Up", CATEGORY_FACES, "+1", "like")
        add("thumbsdown", "👎", "Thumbs Down", CATEGORY_FACES, "-1", "dislike")
        add("clap", "👏", "Clap", CATEGORY_FACES)
        add("wave", "👋", "Wave", CATEGORY_FACES, "hi", "bye")
        add("pray", "🙏", "Please / Thanks", CATEGORY_FACES, "thanks")
        add("muscle", "💪", "Strong", CATEGORY_FACES, "flex")
        add("eyes", "👀", "Eyes", CATEGORY_FACES, "look")

        // Food & Drink highlights
        add("apple", "🍎", "Red Apple", CATEGORY_FOOD, "maca")
        add("banana", "🍌", "Banana", CATEGORY_FOOD)
        add("strawberry", "🍓", "Strawberry", CATEGORY_FOOD, "morango")
        add("watermelon", "🍉", "Watermelon", CATEGORY_FOOD, "melancia")
        add("grapes", "🍇", "Grapes", CATEGORY_FOOD, "uva")
        add("avocado", "🥑", "Avocado", CATEGORY_FOOD, "abacate")
        add("broccoli", "🥦", "Broccoli", CATEGORY_FOOD, "brocolis")
        add("carrot", "🥕", "Carrot", CATEGORY_FOOD, "cenoura")
        add("pizza", "🍕", "Pizza", CATEGORY_FOOD)
        add("burger", "🍔", "Hamburger", CATEGORY_FOOD, "hamburger")
        add("cake", "🎂", "Birthday Cake", CATEGORY_FOOD, "bolo")
        add("candy", "🍬", "Candy", CATEGORY_FOOD, "rare_candy")
        add("coffee", "☕", "Coffee", CATEGORY_FOOD, "cafe")

        // Symbols highlights
        add("heart", "❤️", "Red Heart", CATEGORY_SYMBOLS, "red_heart", "coracao")
        add("fire", "🔥", "Fire", CATEGORY_SYMBOLS, "lit", "fogo")
        add("sparkles", "✨", "Sparkles", CATEGORY_SYMBOLS, "shiny")
        add("star", "⭐", "Star", CATEGORY_SYMBOLS, "estrela")
        add("zap", "⚡", "Lightning", CATEGORY_SYMBOLS, "lightning", "raio")
        add("100", "💯", "100", CATEGORY_SYMBOLS)
        add("check", "✅", "Check Mark", CATEGORY_SYMBOLS, "yes")
        add("cross", "❌", "Cross Mark", CATEGORY_SYMBOLS, "no", "x")
        add("music", "🎵", "Music", CATEGORY_SYMBOLS, "note")

        // Activities & Objects highlights
        add("trophy", "🏆", "Trophy", CATEGORY_ACTIVITIES, "win")
        add("tada", "🎉", "Party Popper", CATEGORY_ACTIVITIES, "celebrate")
        add("video_game", "🎮", "Controller", CATEGORY_ACTIVITIES, "gaming")
        add("crown", "👑", "Crown", CATEGORY_OBJECTS, "king")
        add("gem", "💎", "Gem", CATEGORY_OBJECTS, "diamond")
        add("swords", "⚔️", "Battle", CATEGORY_OBJECTS, "battle", "pvp")
        add("rocket", "🚀", "Rocket", CATEGORY_ACTIVITIES)

        // Auto-populate ALL remaining emojis from the bundled Twemoji COLR font!
        for (cp in HdColorEmojiFont.allCodePoints()) {
            if (cp in registeredCodePoints) continue
            if (isNonStandaloneEmojiCodePoint(cp)) continue

            val rawName = runCatching { Character.getName(cp) }.getOrNull() ?: continue
            val id = deriveShortcodeId(rawName, cp)
            if (orderedEmotes.containsKey(id)) continue

            val glyph = String(Character.toChars(cp))
            val label = humanizeId(id)
            val category = classifyEmojiCategory(cp)
            register(
                SocialEmote(
                    id = id,
                    label = label,
                    category = category,
                    glyph = glyph,
                    custom = false
                )
            )
            registeredCodePoints.add(cp)
        }
    }

    private fun isNonStandaloneEmojiCodePoint(cp: Int): Boolean {
        // Skin tone modifiers, regional indicator letters, variation selectors, tags, combining marks
        if (cp in 0x1F3FB..0x1F3FF) return true
        if (cp in 0x1F1E6..0x1F1FF) return true
        if (cp in 0xFE00..0xFE0F) return true
        if (cp in 0xE0000..0xE007F) return true
        if (cp == 0x200D || cp == 0x20E3) return true
        if (cp in 0x1F9B0..0x1F9B3) return true // hair components
        return false
    }

    private fun deriveShortcodeId(unicodeName: String, cp: Int): String {
        val cleaned = unicodeName.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(32)
            .trimEnd('_')
        return cleaned.takeIf { it.isNotEmpty() && VALID_ID_REGEX.matches(it) }
            ?: "u_${cp.toString(16)}"
    }

    private fun classifyEmojiCategory(cp: Int): String = when (cp) {
        // Smileys, emotions, people, hands, body parts
        in 0x1F600..0x1F64F,
        in 0x1F910..0x1F93F,
        in 0x1F970..0x1F979,
        in 0x1F9D0..0x1F9DF,
        in 0x1F440..0x1F487,
        in 0x1F574..0x1F57A,
        in 0x1F590..0x1F596,
        in 0x1F645..0x1F64F,
        in 0x1FAF0..0x1FAF8,
        in 0x1F90C..0x1F90F,
        in 0x1F9B4..0x1F9BF,
        in 0x1F466..0x1F478,
        in 0x1F47C..0x1F487,
        0x2639, 0x263A, 0x261D, 0x270A, 0x270B, 0x270C, 0x270D -> CATEGORY_FACES

        // Food & Drink (fruits, vegetables, meals, sweets, beverages, utensils)
        in 0x1F32D..0x1F37F,
        in 0x1F950..0x1F96F,
        in 0x1F9C0..0x1F9CB,
        in 0x1FAD0..0x1FADB,
        0x2615, 0x1F382 -> CATEGORY_FOOD

        // Animals, plants, weather & nature
        in 0x1F300..0x1F32C,
        in 0x1F330..0x1F344,
        in 0x1F400..0x1F43F,
        in 0x1F54A..0x1F54A,
        in 0x1F577..0x1F578,
        in 0x1F980..0x1F9AE,
        in 0x1FAB0..0x1FABD,
        in 0x1FABB..0x1FABF,
        0x2600, 0x2601, 0x2602, 0x2603, 0x2604, 0x2614, 0x26C4, 0x26C5, 0x26C8,
        0x26F0, 0x2744 -> CATEGORY_NATURE

        // Activities, sports, celebrations, travel & places
        in 0x1F380..0x1F3CF,
        in 0x1F3D0..0x1F3FA,
        in 0x1F680..0x1F6FF,
        in 0x1F93A..0x1F94F,
        in 0x1F6F0..0x1F6FC,
        in 0x1F9F8..0x1F9FA,
        in 0x26BD..0x26F9,
        0x2708, 0x26F5, 0x26F4, 0x26F2, 0x26FA -> CATEGORY_ACTIVITIES

        // Objects, clothing, tech, tools, office, household
        in 0x1F451..0x1F465,
        in 0x1F488..0x1F4FF,
        in 0x1F500..0x1F5FF,
        in 0x1F6C0..0x1F6FF,
        in 0x1F9E0..0x1F9FF,
        in 0x1FA70..0x1FAAC,
        in 0x231A..0x23F3,
        0x2692, 0x2693, 0x2694, 0x2696, 0x2697, 0x2699, 0x26CF, 0x26D1, 0x26D3,
        0x2702, 0x2709, 0x270F, 0x2712 -> CATEGORY_OBJECTS

        // Hearts, signs, arrows, geometric symbols
        else -> CATEGORY_SYMBOLS
    }

    /**
     * Parses a manifest JSON (object with `emotes` array, single emote object, or raw array)
     * and registers all valid entries. Public for unit testing.
     */
    fun parseManifestJson(
        root: JsonElement,
        defaultNamespace: String = CobblemonSmartphone.ID,
        isCustom: Boolean = true
    ): Int {
        val items: List<JsonElement> = when {
            root.isJsonArray -> root.asJsonArray.toList()
            root.isJsonObject -> {
                val obj = root.asJsonObject
                if (obj.has("emotes") && obj.get("emotes").isJsonArray) {
                    obj.getAsJsonArray("emotes").toList()
                } else {
                    listOf(obj)
                }
            }
            else -> emptyList()
        }

        var count = 0
        for (el in items) {
            if (!el.isJsonObject) continue
            val emote = parseEmoteObject(el.asJsonObject, defaultNamespace, isCustom) ?: continue
            register(emote)
            count++
        }
        if (count > 0) {
            rebuildIndices()
        }
        return count
    }

    private fun parseEmoteObject(
        obj: JsonObject,
        defaultNamespace: String,
        isCustom: Boolean
    ): SocialEmote? {
        val rawId = obj.get("id")?.takeIf { it.isJsonPrimitive }?.asString ?: return null
        val id = sanitizeId(rawId) ?: return null
        val glyph = obj.get("glyph")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotEmpty() }
        val rawTex = obj.get("texture")?.takeIf { it.isJsonPrimitive }?.asString
            ?: if (glyph == null) "$defaultNamespace:textures/gui/social/emotes/$id.png" else null
        val texture = rawTex?.let { ResourceLocation.tryParse(it) }
        if (glyph == null && texture == null) return null

        val label = obj.get("label")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
            ?: humanizeId(id)
        val category = obj.get("category")?.takeIf { it.isJsonPrimitive }?.asString
            ?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            ?: if (isCustom) CATEGORY_CUSTOM else CATEGORY_SYMBOLS
        val aliases = obj.get("aliases")?.takeIf { it.isJsonArray }?.asJsonArray
            ?.mapNotNull { it.takeIf { el -> el.isJsonPrimitive }?.asString?.let(::sanitizeId) }
            ?.distinct()
            ?: emptyList()
        val unicode = obj.get("unicode")?.takeIf { it.isJsonArray }?.asJsonArray
            ?.mapNotNull { it.takeIf { el -> el.isJsonPrimitive }?.asString?.takeIf { s -> s.isNotEmpty() } }
            ?.distinct()
            ?: emptyList()
        val frames = obj.get("frames")?.takeIf { it.isJsonPrimitive }?.asInt?.coerceIn(1, 64) ?: 1
        val frameTimeMs = obj.get("frameTimeMs")?.takeIf { it.isJsonPrimitive }?.asLong?.coerceIn(20L, 5000L) ?: 120L
        val scale = obj.get("scale")?.takeIf { it.isJsonPrimitive }?.asFloat?.coerceIn(0.75f, 1.5f) ?: 1.0f

        return SocialEmote(
            id = id,
            label = label,
            category = category,
            glyph = glyph,
            texture = texture,
            aliases = aliases,
            unicode = unicode,
            frames = frames,
            frameTimeMs = frameTimeMs,
            scale = scale,
            custom = isCustom
        )
    }

    private fun loadLocalConfigEmotes() {
        val dir = resolveLocalEmotesDir() ?: return
        if (!Files.isDirectory(dir)) return
        val mc = runCatching { Minecraft.getInstance() }.getOrNull() ?: return
        val texManager = mc.textureManager ?: return

        runCatching {
            Files.list(dir).use { stream ->
                val pngFiles = stream
                    .filter { Files.isRegularFile(it) && it.fileName.toString().lowercase().endsWith(".png") }
                    .sorted()
                    .toList()

                for (pngPath in pngFiles) {
                    val stem = sanitizeId(pngPath.fileName.toString().substringBeforeLast('.')) ?: continue
                    runCatching {
                        Files.newInputStream(pngPath).use { input ->
                            val image = NativeImage.read(input)
                            val dyn = DynamicTexture(image)
                            val loc = ResourceLocation.fromNamespaceAndPath(
                                CobblemonSmartphone.ID,
                                "dynamic_emote/$stem"
                            )
                            texManager.register(loc, dyn)
                            dynamicTextures[loc] = dyn

                            val sidecar = dir.resolve("$stem.json")
                            val meta = if (Files.isRegularFile(sidecar)) {
                                runCatching {
                                    JsonParser.parseString(Files.readString(sidecar, StandardCharsets.UTF_8)).asJsonObject
                                }.getOrNull()
                            } else null

                            val label = meta?.get("label")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
                                ?: humanizeId(stem)
                            val category = meta?.get("category")?.takeIf { it.isJsonPrimitive }?.asString
                                ?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
                                ?: CATEGORY_CUSTOM
                            val aliases = meta?.get("aliases")?.takeIf { it.isJsonArray }?.asJsonArray
                                ?.mapNotNull { it.takeIf { el -> el.isJsonPrimitive }?.asString?.let(::sanitizeId) }
                                ?.distinct()
                                ?: emptyList()
                            val unicode = meta?.get("unicode")?.takeIf { it.isJsonArray }?.asJsonArray
                                ?.mapNotNull { it.takeIf { el -> el.isJsonPrimitive }?.asString?.takeIf { s -> s.isNotEmpty() } }
                                ?.distinct()
                                ?: emptyList()
                            val frames = meta?.get("frames")?.takeIf { it.isJsonPrimitive }?.asInt?.coerceIn(1, 64) ?: 1
                            val frameTimeMs = meta?.get("frameTimeMs")?.takeIf { it.isJsonPrimitive }?.asLong?.coerceIn(20L, 5000L) ?: 120L
                            val scale = meta?.get("scale")?.takeIf { it.isJsonPrimitive }?.asFloat?.coerceIn(0.75f, 1.5f) ?: 1.0f

                            register(
                                SocialEmote(
                                    id = stem,
                                    label = label,
                                    category = category,
                                    texture = loc,
                                    aliases = aliases,
                                    unicode = unicode,
                                    frames = frames,
                                    frameTimeMs = frameTimeMs,
                                    scale = scale,
                                    custom = true
                                )
                            )
                        }
                    }.onFailure { err ->
                        CobblemonSmartphone.LOGGER.warn("Failed to load local custom emote {}: {}", pngPath.fileName, err.message)
                    }
                }
            }
        }
    }

    private fun resolveLocalEmotesDir(): Path? {
        return runCatching {
            val gameDir = Minecraft.getInstance()?.gameDirectory?.toPath()
            if (gameDir != null) {
                gameDir.resolve("config").resolve("cobblemon_smartphone").resolve("emotes")
            } else {
                Paths.get("config", "cobblemon_smartphone", "emotes")
            }
        }.getOrNull()
    }

    private fun clearDynamicTextures() {
        dynamicTextures.values.forEach { runCatching { it.close() } }
        dynamicTextures.clear()
    }

    fun register(emote: SocialEmote) {
        orderedEmotes[emote.id] = emote
    }

    fun rebuildIndices() {
        lookupByKey.clear()
        unicodeByFirstChar.clear()
        for (emote in orderedEmotes.values) {
            lookupByKey[emote.id] = emote
            for (alias in emote.aliases) {
                lookupByKey.putIfAbsent(alias, emote)
            }
            // Only map custom Unicode overrides to image emotes; standard Unicode renders natively via emoji.ttf
            if (emote.isImageEmote) {
                for (uni in emote.unicode) {
                    if (uni.isEmpty()) continue
                    val list = unicodeByFirstChar.getOrPut(uni[0]) { mutableListOf() }
                    list.add(uni to emote)
                }
            }
        }
        unicodeByFirstChar.values.forEach { list ->
            list.sortByDescending { it.first.length }
        }
    }

    fun resolveShortcode(raw: String): SocialEmote? {
        if (raw.isEmpty()) return null
        val cleaned = raw.removePrefix(":").removeSuffix(":").lowercase()
        return lookupByKey[cleaned]
    }

    fun matchUnicodeAt(text: String, index: Int): Pair<SocialEmote, Int>? {
        if (index < 0 || index >= text.length) return null
        val candidates = unicodeByFirstChar[text[index]] ?: return null
        for ((uni, emote) in candidates) {
            if (text.startsWith(uni, index)) {
                return emote to uni.length
            }
        }
        return null
    }

    fun hasUnicodeMappings(): Boolean = unicodeByFirstChar.isNotEmpty()

    fun all(): List<SocialEmote> = orderedEmotes.values.toList()

    fun categories(): List<String> {
        val present = orderedEmotes.values.map { it.category }.toSet()
        val ordered = mutableListOf<String>()
        for (cat in PREFERRED_CATEGORY_ORDER) {
            if (cat in present) ordered.add(cat)
        }
        for (cat in present) {
            if (cat !in ordered) ordered.add(cat)
        }
        return ordered
    }

    fun byCategory(category: String): List<SocialEmote> {
        if (category == CATEGORY_ALL) return all()
        return orderedEmotes.values.filter { it.category == category }
    }

    fun search(query: String, category: String = CATEGORY_ALL): List<SocialEmote> {
        val base = byCategory(category)
        val q = query.trim().lowercase().removePrefix(":").removeSuffix(":")
        if (q.isEmpty()) return base
        return base.filter { emote ->
            emote.id.contains(q) ||
                emote.label.lowercase().contains(q) ||
                emote.aliases.any { it.contains(q) } ||
                (emote.glyph != null && emote.glyph == q)
        }
    }

    fun sanitizeId(raw: String): String? {
        val normalized = raw.trim().lowercase().replace(' ', '_')
        return normalized.takeIf { VALID_ID_REGEX.matches(it) }
    }

    fun humanizeId(id: String): String =
        id.split('_', '-').filter { it.isNotEmpty() }.joinToString(" ") { part ->
            part.replaceFirstChar { ch -> ch.uppercaseChar() }
        }

    /** Clears all registered emotes and optionally restores built-in font emojis (for unit tests). */
    fun resetForTest(includeBuiltin: Boolean = true) {
        clearDynamicTextures()
        orderedEmotes.clear()
        lookupByKey.clear()
        unicodeByFirstChar.clear()
        lastResourceManager = null
        if (includeBuiltin) {
            registerBuiltinFontEmojis()
            rebuildIndices()
        }
    }
}
