package com.nbp.cobblemon_smartphone.client.gui

import com.google.gson.JsonObject
import com.mojang.authlib.GameProfile
import com.mojang.authlib.properties.Property
import com.nbp.cobblemon_smartphone.social.SocialSkinCache
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.PlayerSkin
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves a player's skin for GUI heads, including players who are not currently online.
 *
 * `connection.getPlayerInfo(uuid)` only knows about players in the current online list, so any
 * author who logged off would otherwise have no skin at all. Falling back to [Minecraft.skinManager]
 * with the server-cached skin texture URL gives us the real skin (fetched once and cached on disk
 * by vanilla) and, while it loads — or in offline/dev environments where it never will — vanilla's
 * own Steve/Alex default. Never returns null, so callers never need a placeholder branch.
 */
object PlayerHeads {

    private const val MAX_CLIENT_CACHE_ENTRIES = 2048

    private data class CachedProfile(
        val skinUrl: String,
        val profile: GameProfile
    )

    /** Bare fallback GameProfiles for players whose skin URL is not yet known. */
    private val profiles = ConcurrentHashMap<UUID, GameProfile>()

    /** Profiles pre-populated with a `textures` property, invalidated automatically if the URL changes. */
    private val profilesWithSkin = ConcurrentHashMap<UUID, CachedProfile>()

    /** Session-wide map of skin URLs received from the server (either inline in views or pushed live). */
    private val knownSkinUrls = ConcurrentHashMap<UUID, String>()

    /**
     * Records a server-provided skin URL for [uuid], invalidating any stale cached profile if the
     * URL changed.
     */
    fun rememberSkinUrl(uuid: UUID, rawUrl: String?) {
        val cleanUrl = SocialSkinCache.sanitizeUrl(rawUrl) ?: return
        if (knownSkinUrls.size >= MAX_CLIENT_CACHE_ENTRIES && !knownSkinUrls.containsKey(uuid)) {
            knownSkinUrls.clear()
            profilesWithSkin.clear()
        }
        val previous = knownSkinUrls.put(uuid, cleanUrl)
        if (previous != cleanUrl) {
            profilesWithSkin.remove(uuid)
        }
    }

    fun rememberSkinUrls(skins: Map<UUID, String>) {
        skins.forEach { (uuid, url) -> rememberSkinUrl(uuid, url) }
    }

    internal fun knownSkinUrlFor(uuid: UUID): String? = knownSkinUrls[uuid]

    /**
     * Resolves a skin for the given [uuid].
     *
     * @param skinUrl optional skin texture URL resolved by the server. When provided, the
     *   [GameProfile] is pre-populated with a `textures` property so vanilla's [SkinManager] can
     *   download and cache it immediately instead of failing with a bare profile.
     */
    fun skinFor(uuid: UUID, name: String, skinUrl: String? = null): PlayerSkin {
        val minecraft = Minecraft.getInstance()

        val cleanProvided = SocialSkinCache.sanitizeUrl(skinUrl)
        if (cleanProvided != null) {
            rememberSkinUrl(uuid, cleanProvided)
        }

        // Online players are authoritative and already synced — no lookup needed.
        minecraft.connection?.getPlayerInfo(uuid)?.let { return it.skin }

        val effectiveUrl = cleanProvided ?: knownSkinUrls[uuid]

        val profile = if (effectiveUrl != null) {
            val existing = profilesWithSkin[uuid]
            if (existing != null && existing.skinUrl == effectiveUrl) {
                existing.profile
            } else {
                if (profilesWithSkin.size >= MAX_CLIENT_CACHE_ENTRIES) {
                    profilesWithSkin.clear()
                }
                val created = GameProfile(uuid, name).also {
                    it.properties.put("textures", Property("textures", encodeSkinTexture(effectiveUrl)))
                }
                profilesWithSkin[uuid] = CachedProfile(effectiveUrl, created)
                created
            }
        } else {
            if (profiles.size >= MAX_CLIENT_CACHE_ENTRIES && !profiles.containsKey(uuid)) {
                profiles.clear()
            }
            profiles.computeIfAbsent(uuid) { GameProfile(uuid, name) }
        }
        return minecraft.skinManager.getInsecureSkin(profile)
    }

    fun clear() {
        profiles.clear()
        profilesWithSkin.clear()
        knownSkinUrls.clear()
    }

    internal fun encodeSkinTexture(url: String): String {
        val json = JsonObject().apply {
            add("textures", JsonObject().apply {
                add("SKIN", JsonObject().apply {
                    addProperty("url", url)
                })
            })
        }
        return Base64.getEncoder().encodeToString(json.toString().toByteArray(StandardCharsets.UTF_8))
    }
}
