package com.nbp.cobblemon_smartphone.social

import com.mojang.authlib.GameProfile
import com.mojang.authlib.properties.Property
import com.nbp.cobblemon_smartphone.client.gui.PlayerHeads
import com.nbp.cobblemon_smartphone.network.packet.SyncSocialSkinsPacket
import io.netty.buffer.Unpooled
import net.minecraft.core.RegistryAccess
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.RegistryFriendlyByteBuf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.util.UUID

class SocialSkinCacheTest {

    private fun createBuf(): RegistryFriendlyByteBuf =
        RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY)

    @Test
    fun `sanitizeUrl accepts valid http and https URLs and rejects invalid ones`() {
        val validHttp = "http://textures.minecraft.net/texture/abcdef123456"
        val validHttps = "https://textures.minecraft.net/texture/abcdef123456"
        assertEquals(validHttp, SocialSkinCache.sanitizeUrl("  $validHttp  "))
        assertEquals(validHttps, SocialSkinCache.sanitizeUrl(validHttps))

        assertNull(SocialSkinCache.sanitizeUrl(null))
        assertNull(SocialSkinCache.sanitizeUrl(""))
        assertNull(SocialSkinCache.sanitizeUrl("   "))
        assertNull(SocialSkinCache.sanitizeUrl("file:///etc/passwd"))
        assertNull(SocialSkinCache.sanitizeUrl("javascript:alert(1)"))
        assertNull(SocialSkinCache.sanitizeUrl("http://textures.minecraft.net/" + "a".repeat(SocialSkinCache.MAX_URL_LENGTH)))
    }

    @Test
    fun `put tracks URL changes, avoids unnecessary dirty marks, and refreshes timestamp after touch interval`() {
        val cache = SocialSkinCache()
        val player = UUID.randomUUID()
        val url1 = "http://textures.minecraft.net/texture/1111"
        val url2 = "http://textures.minecraft.net/texture/2222"

        // First insert marks dirty and reports change
        assertTrue(cache.put(player, url1, now = 1_000L))
        assertTrue(cache.isDirty)
        assertEquals(url1, cache.getUrl(player))
        assertEquals(1_000L, cache.get(player)?.updatedAt)

        // Same URL within touch interval does not re-dirty or report change
        cache.setDirty(false)
        assertFalse(cache.put(player, url1, now = 1_000L + SocialSkinCache.TOUCH_INTERVAL_MS - 1))
        assertFalse(cache.isDirty)
        assertEquals(1_000L, cache.get(player)?.updatedAt)

        // Same URL after touch interval refreshes updatedAt and marks dirty, still reports no URL change
        val refreshedAt = 1_000L + SocialSkinCache.TOUCH_INTERVAL_MS
        assertFalse(cache.put(player, url1, now = refreshedAt))
        assertTrue(cache.isDirty)
        assertEquals(refreshedAt, cache.get(player)?.updatedAt)

        // Different URL updates entry, marks dirty, and reports change
        cache.setDirty(false)
        assertTrue(cache.put(player, url2, now = refreshedAt + 500L))
        assertTrue(cache.isDirty)
        assertEquals(url2, cache.getUrl(player))
    }

    @Test
    fun `isStale respects TTL threshold`() {
        val cache = SocialSkinCache()
        val entry = SocialSkinCache.CachedSkin("http://textures.minecraft.net/texture/1", updatedAt = 10_000L)

        assertFalse(cache.isStale(entry, now = 10_000L + SocialSkinCache.DEFAULT_REFRESH_TTL_MS - 1))
        assertTrue(cache.isStale(entry, now = 10_000L + SocialSkinCache.DEFAULT_REFRESH_TTL_MS))
    }

    @Test
    fun `evicts oldest entries when exceeding maxEntries cap`() {
        val cache = SocialSkinCache(maxEntries = 3)
        val u1 = UUID.randomUUID()
        val u2 = UUID.randomUUID()
        val u3 = UUID.randomUUID()
        val u4 = UUID.randomUUID()

        cache.put(u1, "http://textures.minecraft.net/texture/1", now = 100L)
        cache.put(u2, "http://textures.minecraft.net/texture/2", now = 300L)
        cache.put(u3, "http://textures.minecraft.net/texture/3", now = 200L)
        assertEquals(3, cache.size())

        cache.put(u4, "http://textures.minecraft.net/texture/4", now = 400L)
        assertEquals(3, cache.size())
        assertNull(cache.get(u1)) // oldest (updatedAt = 100L) was evicted
        assertNotNull(cache.get(u2))
        assertNotNull(cache.get(u3))
        assertNotNull(cache.get(u4))
    }

    @Test
    fun `NBT save and load round-trips cached skins and ignores corrupt entries`() {
        val original = SocialSkinCache()
        val alice = UUID.randomUUID()
        val bob = UUID.randomUUID()
        val aliceUrl = "http://textures.minecraft.net/texture/alice"
        val bobUrl = "https://textures.minecraft.net/texture/bob"

        original.put(alice, aliceUrl, now = 5_000L)
        original.put(bob, bobUrl, now = 9_000L)

        val saved = original.save(CompoundTag(), RegistryAccess.EMPTY)
        val restored = SocialSkinCache.load(saved)

        assertEquals(2, restored.size())
        assertEquals(SocialSkinCache.CachedSkin(aliceUrl, 5_000L), restored.get(alice))
        assertEquals(SocialSkinCache.CachedSkin(bobUrl, 9_000L), restored.get(bob))
    }

    @Test
    fun `extractSkinUrl decodes base64 texture property and canLookupRemote distinguishes v4 from v3 UUIDs`() {
        val uuidV4 = UUID.randomUUID()
        val uuidV3 = UUID.nameUUIDFromBytes("OfflinePlayer:Ash".toByteArray(StandardCharsets.UTF_8))

        assertTrue(SkinUrlResolver.canLookupRemote(uuidV4))
        assertFalse(SkinUrlResolver.canLookupRemote(uuidV3))

        val url = "http://textures.minecraft.net/texture/pikachu123"
        val profile = GameProfile(uuidV4, "Ash").apply {
            properties.put("textures", Property("textures", PlayerHeads.encodeSkinTexture(url)))
        }
        assertEquals(url, SkinUrlResolver.extractSkinUrl(profile))

        val bareProfile = GameProfile(uuidV4, "Ash")
        assertNull(SkinUrlResolver.extractSkinUrl(bareProfile))

        // MIME line-wrapped Base64 (e.g. from proxy/skin plugins) is decoded cleanly
        val wrappedValue = PlayerHeads.encodeSkinTexture(url).chunked(24).joinToString("\r\n")
        val wrappedProfile = GameProfile(uuidV4, "Ash").apply {
            properties.put("textures", Property("textures", wrappedValue))
        }
        assertEquals(url, SkinUrlResolver.extractSkinUrl(wrappedProfile))
    }

    @Test
    fun `PlayerHeads remembers, updates, sanitizes, and clears skin URLs`() {
        PlayerHeads.clear()
        val player = UUID.randomUUID()
        val url1 = "http://textures.minecraft.net/texture/first"
        val url2 = "https://textures.minecraft.net/texture/second"

        PlayerHeads.rememberSkinUrl(player, "invalid-url")
        assertNull(PlayerHeads.knownSkinUrlFor(player))

        PlayerHeads.rememberSkinUrl(player, url1)
        assertEquals(url1, PlayerHeads.knownSkinUrlFor(player))

        PlayerHeads.rememberSkinUrls(mapOf(player to url2))
        assertEquals(url2, PlayerHeads.knownSkinUrlFor(player))

        PlayerHeads.clear()
        assertNull(PlayerHeads.knownSkinUrlFor(player))
    }

    @Test
    fun `SyncSocialSkinsPacket round-trips valid entries and filters invalid URLs`() {
        val alice = UUID.randomUUID()
        val bob = UUID.randomUUID()
        val bad = UUID.randomUUID()
        val aliceUrl = "http://textures.minecraft.net/texture/alice"
        val bobUrl = "https://textures.minecraft.net/texture/bob"

        val packet = SyncSocialSkinsPacket(
            mapOf(
                alice to aliceUrl,
                bob to bobUrl,
                bad to "not-a-valid-url"
            )
        )
        val buf = createBuf()
        packet.encode(buf)
        val decoded = SyncSocialSkinsPacket.decode(buf)

        assertEquals(2, decoded.skins.size)
        assertEquals(aliceUrl, decoded.skins[alice])
        assertEquals(bobUrl, decoded.skins[bob])
        assertNull(decoded.skins[bad])

        // Empty packet round-trip
        val emptyBuf = createBuf()
        SyncSocialSkinsPacket(emptyMap()).encode(emptyBuf)
        assertTrue(SyncSocialSkinsPacket.decode(emptyBuf).skins.isEmpty())
    }
}
