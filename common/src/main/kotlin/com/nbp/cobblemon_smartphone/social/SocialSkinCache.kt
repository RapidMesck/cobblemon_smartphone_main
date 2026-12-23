package com.nbp.cobblemon_smartphone.social

import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.Tag
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.saveddata.SavedData
import java.util.UUID

/**
 * World-level persistent cache of player skin texture URLs used for Social app face icons.
 *
 * Vanilla's `usercache.json` ([net.minecraft.server.players.GameProfileCache]) only stores
 * UUIDs and usernames — never the `textures` property — so offline players would otherwise
 * fall back to default Steve/Alex faces as soon as they log out or the server restarts.
 *
 * Persisted alongside the world in `data/cobblemon_smartphone_social_skins.dat`.
 */
class SocialSkinCache internal constructor(
    private val maxEntries: Int
) : SavedData() {
    constructor() : this(MAX_ENTRIES)

    data class CachedSkin(
        val skinUrl: String,
        val updatedAt: Long
    )

    private val entries = mutableMapOf<UUID, CachedSkin>()

    fun get(uuid: UUID): CachedSkin? = entries[uuid]

    fun getUrl(uuid: UUID): String? = entries[uuid]?.skinUrl

    fun size(): Int = entries.size

    fun snapshot(): Map<UUID, String> = entries.mapValues { it.value.skinUrl }

    /**
     * Stores or refreshes the cached skin URL for [uuid].
     *
     * @return `true` if the stored URL was newly added or changed (so callers know whether to
     *   push an update to clients); `false` if the URL was invalid or unchanged.
     */
    fun put(uuid: UUID, rawUrl: String, now: Long = System.currentTimeMillis()): Boolean {
        val cleanUrl = sanitizeUrl(rawUrl) ?: return false
        val existing = entries[uuid]
        if (existing != null && existing.skinUrl == cleanUrl) {
            if (now - existing.updatedAt >= TOUCH_INTERVAL_MS) {
                entries[uuid] = CachedSkin(cleanUrl, now)
                setDirty()
            }
            return false
        }
        entries[uuid] = CachedSkin(cleanUrl, now)
        enforceCap()
        setDirty()
        return true
    }

    fun isStale(entry: CachedSkin, now: Long = System.currentTimeMillis(), ttlMs: Long = DEFAULT_REFRESH_TTL_MS): Boolean {
        return now - entry.updatedAt >= ttlMs
    }

    fun remove(uuid: UUID): Boolean {
        val removed = entries.remove(uuid) != null
        if (removed) setDirty()
        return removed
    }

    fun clear(): Int {
        val count = entries.size
        if (count > 0) {
            entries.clear()
            setDirty()
        }
        return count
    }

    private fun enforceCap() {
        if (entries.size <= maxEntries) return
        val toEvict = entries.size - maxEntries
        entries.entries
            .sortedBy { it.value.updatedAt }
            .take(toEvict)
            .map { it.key }
            .forEach { entries.remove(it) }
    }

    override fun save(tag: CompoundTag, provider: HolderLookup.Provider): CompoundTag {
        val list = ListTag()
        entries.forEach { (uuid, cached) ->
            val entryTag = CompoundTag()
            entryTag.putUUID(UUID_KEY, uuid)
            entryTag.putString(URL_KEY, cached.skinUrl)
            entryTag.putLong(UPDATED_AT_KEY, cached.updatedAt)
            list.add(entryTag)
        }
        tag.put(SKINS_KEY, list)
        return tag
    }

    companion object {
        private const val NAME = "cobblemon_smartphone_social_skins"
        private const val SKINS_KEY = "skins"
        private const val UUID_KEY = "uuid"
        private const val URL_KEY = "url"
        private const val UPDATED_AT_KEY = "updated_at"

        const val MAX_URL_LENGTH = 512
        const val MAX_ENTRIES = 10_000
        /** Minimum interval before bumping [CachedSkin.updatedAt] on disk for an unchanged URL. */
        const val TOUCH_INTERVAL_MS = 60L * 60L * 1000L // 1 hour
        /** Age after which an offline player's cached skin triggers a background refresh. */
        const val DEFAULT_REFRESH_TTL_MS = 24L * 60L * 60L * 1000L // 24 hours

        fun sanitizeUrl(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()
            if (trimmed.length > MAX_URL_LENGTH) return null
            if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return null
            return trimmed
        }

        internal fun load(tag: CompoundTag): SocialSkinCache {
            val cache = SocialSkinCache()
            if (tag.contains(SKINS_KEY)) {
                tag.getList(SKINS_KEY, Tag.TAG_COMPOUND.toInt()).forEach { element ->
                    val entryTag = element as? CompoundTag ?: return@forEach
                    if (!entryTag.hasUUID(UUID_KEY)) return@forEach
                    val uuid = entryTag.getUUID(UUID_KEY)
                    val url = sanitizeUrl(entryTag.getString(URL_KEY)) ?: return@forEach
                    val updatedAt = entryTag.getLong(UPDATED_AT_KEY).coerceAtLeast(0L)
                    cache.entries[uuid] = CachedSkin(url, updatedAt)
                }
            }
            cache.enforceCap()
            return cache
        }

        private val factory: Factory<SocialSkinCache>
            get() = Factory({ SocialSkinCache() }, { tag, _ -> load(tag) }, null)

        fun get(server: MinecraftServer): SocialSkinCache =
            server.overworld().dataStorage.computeIfAbsent(factory, NAME)

        /** Null-safe lookup for lifecycle hooks where the overworld may not be available (e.g. shutdown). */
        fun getOrNull(server: MinecraftServer): SocialSkinCache? =
            server.overworld()?.dataStorage?.computeIfAbsent(factory, NAME)
    }
}
