package com.nbp.cobblemon_smartphone.client.ui.hd

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.nbp.cobblemon_smartphone.util.PreferencesSaver
import net.minecraft.client.Minecraft
import java.io.File
import kotlin.math.roundToInt

/**
 * Visual rendering style for the unified smartphone UI engine.
 * [PIXEL] (default) renders with Minecraft's crisp pixel font, sharp corners, hard shadows, and
 * nearest-neighbor textures/icons. [HD] renders with anti-aliased vector typography, rounded
 * surfaces, soft drop shadows, and mipmapped vector icons.
 */
enum class HdUiStyle {
    PIXEL,
    HD
}

/** The part of the top of the screen where notifications show up. */
enum class NotificationSide {
    LEFT,
    CENTER,
    RIGHT
}

/**
 * Client-side preference state for the unified smartphone UI system.
 * Persists across sessions via [PreferencesSaver] when a player is loaded.
 */
object HdUiPreferences {
    private const val PREF_SOCIAL_HD = "cobblemonsmartphone_social_hd"
    private const val PREF_HD_SCALE = "cobblemonsmartphone_hd_scale"
    private const val PREF_UI_STYLE = "cobblemonsmartphone_ui_style"
    private const val PREF_SOCIAL_AUTO_LOAD_PHOTOS = "cobblemonsmartphone_social_auto_load_photos"
    private const val PREF_SOCIAL_LAST_SEEN_POST = "cobblemonsmartphone_social_last_seen_post"

    private data class ClientPrefsFile(
        var autoLoadSocialPhotos: Boolean = false,
        var messagePreview: Boolean = true,
        var notificationSide: NotificationSide? = NotificationSide.CENTER,
        var lastSeenPostByWorld: MutableMap<String, Long> = linkedMapOf()
    )

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private var cachedFilePrefs: ClientPrefsFile? = null

    private var socialHdOverride: Boolean? = null
    private var scaleOverride: Float? = null
    private var styleOverride: HdUiStyle? = null
    private var autoLoadPhotosOverride: Boolean? = null
    private var lastSeenPostIdOverride: Long? = null

    private fun clientPrefsFile(): File? {
        val gameDir = runCatching { Minecraft.getInstance()?.gameDirectory }.getOrNull() ?: return null
        return File(File(gameDir, "config"), "cobblemon_smartphone_client.json")
    }

    private fun loadClientPrefsFile(): ClientPrefsFile {
        cachedFilePrefs?.let { return it }
        val file = clientPrefsFile() ?: return ClientPrefsFile()
        val loaded = runCatching {
            if (file.isFile) {
                file.bufferedReader().use { gson.fromJson(it, ClientPrefsFile::class.java) }
            } else null
        }.getOrNull() ?: ClientPrefsFile()
        if (loaded.lastSeenPostByWorld == null) {
            loaded.lastSeenPostByWorld = linkedMapOf()
        }
        cachedFilePrefs = loaded
        return loaded
    }

    private fun saveClientPrefsFile(data: ClientPrefsFile) {
        cachedFilePrefs = data
        val file = clientPrefsFile() ?: return
        runCatching {
            file.parentFile?.mkdirs()
            file.bufferedWriter().use { gson.toJson(data, it) }
        }
    }

    private fun currentWorldKey(): String {
        val mc = runCatching { Minecraft.getInstance() }.getOrNull() ?: return "default"
        mc.singleplayerServer?.worldData?.levelName?.takeIf { it.isNotBlank() }?.let {
            return "sp:$it"
        }
        mc.currentServer?.ip?.takeIf { it.isNotBlank() }?.let {
            return "mp:$it"
        }
        return "default"
    }

    /** Clears per-world/server session overrides on disconnect so values never leak across worlds. */
    fun onSessionCleared() {
        lastSeenPostIdOverride = null
    }

    fun getUiStyle(): HdUiStyle {
        styleOverride?.let { return it }
        val player = runCatching { Minecraft.getInstance()?.player }.getOrNull() as? PreferencesSaver
            ?: return HdUiStyle.PIXEL
        val tag = player.`cobblemonsmartphone$getSavedPreferences`()
        val raw = if (tag.contains(PREF_UI_STYLE)) tag.getString(PREF_UI_STYLE) else ""
        return if (raw.equals("hd", ignoreCase = true)) HdUiStyle.HD else HdUiStyle.PIXEL
    }

    fun setUiStyle(style: HdUiStyle) {
        styleOverride = style
        val player = runCatching { Minecraft.getInstance()?.player }.getOrNull() as? PreferencesSaver ?: return
        player.`cobblemonsmartphone$getSavedPreferences`().putString(PREF_UI_STYLE, style.name.lowercase())
    }

    fun toggleUiStyle(): HdUiStyle {
        val next = if (getUiStyle() == HdUiStyle.PIXEL) HdUiStyle.HD else HdUiStyle.PIXEL
        setUiStyle(next)
        return next
    }

    fun isHdStyle(): Boolean = getUiStyle() == HdUiStyle.HD

    /** Resets in-memory overrides (useful in unit tests). */
    internal fun resetOverridesForTest() {
        socialHdOverride = null
        scaleOverride = null
        styleOverride = null
        autoLoadPhotosOverride = null
        lastSeenPostIdOverride = null
        cachedFilePrefs = null
    }

    fun isAutoLoadSocialPhotos(): Boolean {
        autoLoadPhotosOverride?.let { return it }
        val filePrefs = loadClientPrefsFile()
        if (clientPrefsFile()?.isFile == true) {
            return filePrefs.autoLoadSocialPhotos
        }
        val player = runCatching { Minecraft.getInstance()?.player }.getOrNull() as? PreferencesSaver ?: return false
        val tag = player.`cobblemonsmartphone$getSavedPreferences`()
        return if (tag.contains(PREF_SOCIAL_AUTO_LOAD_PHOTOS)) tag.getBoolean(PREF_SOCIAL_AUTO_LOAD_PHOTOS) else false
    }

    fun setAutoLoadSocialPhotos(enabled: Boolean) {
        autoLoadPhotosOverride = enabled
        val filePrefs = loadClientPrefsFile()
        filePrefs.autoLoadSocialPhotos = enabled
        saveClientPrefsFile(filePrefs)
        val player = runCatching { Minecraft.getInstance()?.player }.getOrNull() as? PreferencesSaver ?: return
        player.`cobblemonsmartphone$getSavedPreferences`().putBoolean(PREF_SOCIAL_AUTO_LOAD_PHOTOS, enabled)
    }

    /** Whether the notification of a message shows what it says. */
    fun isMessagePreviewEnabled(): Boolean = loadClientPrefsFile().messagePreview

    fun setMessagePreviewEnabled(enabled: Boolean) {
        saveClientPrefsFile(loadClientPrefsFile().also { it.messagePreview = enabled })
    }

    /** Where on the screen the notifications show up. */
    fun getNotificationSide(): NotificationSide = loadClientPrefsFile().notificationSide ?: NotificationSide.CENTER

    fun setNotificationSide(side: NotificationSide) {
        saveClientPrefsFile(loadClientPrefsFile().also { it.notificationSide = side })
    }

    fun getSocialLastSeenPostId(): Long {
        lastSeenPostIdOverride?.let { return it }
        val filePrefs = loadClientPrefsFile()
        val key = currentWorldKey()
        val fromFile = filePrefs.lastSeenPostByWorld[key]
        if (fromFile != null && fromFile > 0L) {
            return fromFile
        }
        val player = runCatching { Minecraft.getInstance()?.player }.getOrNull() as? PreferencesSaver ?: return 0L
        val tag = player.`cobblemonsmartphone$getSavedPreferences`()
        return if (tag.contains(PREF_SOCIAL_LAST_SEEN_POST)) tag.getLong(PREF_SOCIAL_LAST_SEEN_POST) else 0L
    }

    fun setSocialLastSeenPostId(postId: Long) {
        val clamped = postId.coerceAtLeast(0L)
        lastSeenPostIdOverride = clamped
        val filePrefs = loadClientPrefsFile()
        filePrefs.lastSeenPostByWorld[currentWorldKey()] = clamped
        saveClientPrefsFile(filePrefs)
        val player = runCatching { Minecraft.getInstance()?.player }.getOrNull() as? PreferencesSaver ?: return
        player.`cobblemonsmartphone$getSavedPreferences`().putLong(PREF_SOCIAL_LAST_SEEN_POST, clamped)
    }

    fun isSocialHdEnabled(): Boolean {
        socialHdOverride?.let { return it }
        val player = runCatching { Minecraft.getInstance()?.player }.getOrNull() as? PreferencesSaver ?: return false
        val tag = player.`cobblemonsmartphone$getSavedPreferences`()
        return if (tag.contains(PREF_SOCIAL_HD)) tag.getBoolean(PREF_SOCIAL_HD) else false
    }

    fun setSocialHdEnabled(enabled: Boolean) {
        socialHdOverride = enabled
        val player = runCatching { Minecraft.getInstance()?.player }.getOrNull() as? PreferencesSaver ?: return
        player.`cobblemonsmartphone$getSavedPreferences`().putBoolean(PREF_SOCIAL_HD, enabled)
    }

    fun getUserScale(): Float {
        scaleOverride?.let { return it }
        val player = runCatching { Minecraft.getInstance()?.player }.getOrNull() as? PreferencesSaver ?: return 1.0f
        val tag = player.`cobblemonsmartphone$getSavedPreferences`()
        val raw = if (tag.contains(PREF_HD_SCALE)) tag.getFloat(PREF_HD_SCALE) else 1.0f
        return raw.coerceIn(HdViewport.MIN_USER_SCALE, HdViewport.MAX_USER_SCALE)
    }

    fun setUserScale(scale: Float) {
        val clamped = ((scale.coerceIn(HdViewport.MIN_USER_SCALE, HdViewport.MAX_USER_SCALE) * 20f).roundToInt() / 20f)
        scaleOverride = clamped
        val player = runCatching { Minecraft.getInstance()?.player }.getOrNull() as? PreferencesSaver ?: return
        player.`cobblemonsmartphone$getSavedPreferences`().putFloat(PREF_HD_SCALE, clamped)
    }

    fun adjustUserScale(delta: Float): Float {
        val next = getUserScale() + delta
        setUserScale(next)
        return getUserScale()
    }
}
