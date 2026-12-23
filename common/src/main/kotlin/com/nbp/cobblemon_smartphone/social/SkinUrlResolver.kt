package com.nbp.cobblemon_smartphone.social

import com.google.gson.JsonParser
import com.mojang.authlib.GameProfile
import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.network.packet.SyncSocialSkinsPacket
import net.minecraft.Util
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/**
 * Resolves and caches player skin texture URLs on the server so the Social app can render
 * face icons reliably for offline players and across server restarts.
 *
 * Resolution order:
 * 1. Online player's live [GameProfile] (authoritative — also captures skin mods like SkinRestorer)
 * 2. Persistent world [SocialSkinCache] (instant, survives logout and server restarts)
 * 3. Vanilla [MinecraftServer.getProfileCache] (in case another mod populated its properties)
 * 4. Bounded async lookup via [MinecraftServer.getSessionService] for uncached or stale v4 UUIDs,
 *    persisting the result and pushing it live to online clients via [SyncSocialSkinsPacket].
 */
object SkinUrlResolver {

    private const val MAX_CONCURRENT_LOOKUPS = 2
    private const val MAX_QUEUE_SIZE = 64
    private const val NEGATIVE_CACHE_TTL_MS = 15L * 60L * 1000L // 15 minutes
    private const val MAX_NEGATIVE_ENTRIES = 2048

    private val generation = AtomicInteger(0)
    private val lock = Any()
    private val inFlight = mutableSetOf<UUID>()
    private val pendingQueue = ArrayDeque<UUID>()
    private val negativeCache = mutableMapOf<UUID, Long>()

    /**
     * Records a player's current skin URL into the persistent server cache.
     * Should be called on player join and disconnect on the server thread.
     */
    fun cacheFromPlayer(server: MinecraftServer, player: ServerPlayer) {
        val url = extractSkinUrl(player.gameProfile) ?: return
        synchronized(lock) {
            negativeCache.remove(player.uuid)
        }
        val cache = SocialSkinCache.getOrNull(server) ?: return
        val changed = cache.put(player.uuid, url)
        if (changed) {
            // Exclude the player themselves: on join they already have their own skin locally,
            // and on disconnect their connection is closing.
            broadcastSkinUpdate(server, player.uuid, url, excludeUuid = player.uuid)
        }
    }

    /**
     * Resolves a player's skin URL on the server thread without ever blocking on network I/O.
     */
    fun resolve(server: MinecraftServer, uuid: UUID): String? {
        val cache = SocialSkinCache.getOrNull(server)

        // 1. Online player is authoritative and captures live skin-mod changes.
        val onlinePlayer = server.playerList.getPlayer(uuid)
        if (onlinePlayer != null) {
            val liveUrl = extractSkinUrl(onlinePlayer.gameProfile)
            if (liveUrl != null) {
                synchronized(lock) { negativeCache.remove(uuid) }
                cache?.put(uuid, liveUrl)
                return liveUrl
            }
        }

        // 2. Persistent server cache (instant, survives logout and restarts).
        val cached = cache?.get(uuid)
        if (cached != null) {
            if (cache.isStale(cached)) {
                scheduleAsyncLookup(server, uuid)
            }
            return cached.skinUrl
        }

        // 3. Vanilla profile cache fallback (usually lacks textures, but cheap to check).
        val profile = server.profileCache?.get(uuid)?.orElse(null)
        if (profile != null) {
            val cachedProfileUrl = extractSkinUrl(profile)
            if (cachedProfileUrl != null) {
                cache?.put(uuid, cachedProfileUrl)
                return cachedProfileUrl
            }
        }

        // 4. Cache miss for an offline player: trigger a background session lookup.
        scheduleAsyncLookup(server, uuid)
        return null
    }

    fun extractSkinUrl(profile: GameProfile): String? {
        val texturesProperty = profile.properties.get("textures")?.firstOrNull() ?: return null
        return try {
            val decoded = String(Base64.getMimeDecoder().decode(texturesProperty.value), StandardCharsets.UTF_8)
            val json = JsonParser.parseString(decoded).asJsonObject
            val rawUrl = json.getAsJsonObject("textures")
                ?.getAsJsonObject("SKIN")
                ?.get("url")?.asString
            SocialSkinCache.sanitizeUrl(rawUrl)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Only version-4 (random / Mojang) UUIDs exist on Mojang's session service.
     * Version-3 (offline-mode `OfflinePlayer:<name>`) UUIDs can never be fetched remotely
     * and are skipped to avoid pointless HTTP calls (their skins are still cached on join
     * if a skin mod populates `player.gameProfile`).
     */
    internal fun canLookupRemote(uuid: UUID): Boolean = uuid.version() == 4

    fun clearAll() {
        generation.incrementAndGet()
        synchronized(lock) {
            inFlight.clear()
            pendingQueue.clear()
            negativeCache.clear()
        }
    }

    private fun scheduleAsyncLookup(server: MinecraftServer, uuid: UUID) {
        if (!canLookupRemote(uuid) || !server.isRunning) return

        val now = System.currentTimeMillis()
        val myGen = generation.get()
        val shouldStartNow: Boolean

        synchronized(lock) {
            val lastFailure = negativeCache[uuid]
            if (lastFailure != null && now - lastFailure < NEGATIVE_CACHE_TTL_MS) {
                return
            }
            if (uuid in inFlight || uuid in pendingQueue) {
                return
            }
            if (inFlight.size < MAX_CONCURRENT_LOOKUPS) {
                inFlight.add(uuid)
                shouldStartNow = true
            } else if (pendingQueue.size < MAX_QUEUE_SIZE) {
                pendingQueue.addLast(uuid)
                shouldStartNow = false
            } else {
                return
            }
        }

        if (shouldStartNow) {
            launchLookup(server, uuid, myGen)
        }
    }

    private fun launchLookup(server: MinecraftServer, uuid: UUID, myGen: Int) {
        Util.nonCriticalIoPool().execute {
            val fetchedUrl = try {
                if (generation.get() != myGen || !server.isRunning) {
                    null
                } else {
                    server.sessionService?.fetchProfile(uuid, false)
                        ?.profile
                        ?.let { extractSkinUrl(it) }
                }
            } catch (e: Exception) {
                CobblemonSmartphone.LOGGER.debug("Failed to fetch remote skin profile for {}: {}", uuid, e.message)
                null
            }

            val nextUuid: UUID? = synchronized(lock) {
                inFlight.remove(uuid)
                if (fetchedUrl == null && generation.get() == myGen) {
                    recordNegativeLookupLocked(uuid, System.currentTimeMillis())
                }
                if (generation.get() == myGen && server.isRunning && inFlight.size < MAX_CONCURRENT_LOOKUPS) {
                    pendingQueue.removeFirstOrNull()?.also { inFlight.add(it) }
                } else {
                    null
                }
            }

            if (fetchedUrl != null && generation.get() == myGen && server.isRunning) {
                runCatching {
                    server.execute {
                        if (generation.get() != myGen || !server.isRunning) return@execute
                        val cache = SocialSkinCache.getOrNull(server) ?: return@execute
                        val changed = cache.put(uuid, fetchedUrl)
                        if (changed) {
                            broadcastSkinUpdate(server, uuid, fetchedUrl)
                        }
                    }
                }
            }

            if (nextUuid != null) {
                launchLookup(server, nextUuid, myGen)
            }
        }
    }

    private fun recordNegativeLookupLocked(uuid: UUID, now: Long) {
        negativeCache[uuid] = now
        if (negativeCache.size > MAX_NEGATIVE_ENTRIES) {
            val cutoff = now - NEGATIVE_CACHE_TTL_MS
            negativeCache.entries.removeIf { it.value < cutoff }
            if (negativeCache.size > MAX_NEGATIVE_ENTRIES) {
                val oldest = negativeCache.entries.minByOrNull { it.value }?.key
                if (oldest != null) negativeCache.remove(oldest)
            }
        }
    }

    private fun broadcastSkinUpdate(
        server: MinecraftServer,
        uuid: UUID,
        url: String,
        excludeUuid: UUID? = null
    ) {
        val packet = SyncSocialSkinsPacket(mapOf(uuid to url))
        server.playerList.players.forEach { viewer ->
            if (viewer.uuid == excludeUuid || viewer.hasDisconnected()) return@forEach
            runCatching { packet.sendToPlayer(viewer) }
        }
    }
}
