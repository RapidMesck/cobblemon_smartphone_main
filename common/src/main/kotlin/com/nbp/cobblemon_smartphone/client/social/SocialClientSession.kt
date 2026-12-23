package com.nbp.cobblemon_smartphone.client.social

import com.nbp.cobblemon_smartphone.client.notification.NotificationCenter
import com.nbp.cobblemon_smartphone.social.CallGroupType

/** Server-provided Social rules plus lifecycle cleanup for client-only presentation state. */
object SocialClientSession {
    data class Capabilities(
        val enabled: Boolean = false,
        val callsEnabled: Boolean = false,
        val battleEnabled: Boolean = false,
        val tradeEnabled: Boolean = false,
        val maxPostLength: Int = 280,
        val maxMessageLength: Int = 280,
        val postCooldownSeconds: Int = 30,
        val messageCooldownSeconds: Int = 1,
        val threadPageSize: Int = 30,
        val allowCustomDisplayNames: Boolean = true,
        val defaultCallGroupType: CallGroupType = CallGroupType.NORMAL
    )

    var capabilities = Capabilities()
        private set

    fun apply(value: Capabilities) {
        capabilities = value
    }

    fun clear() {
        capabilities = Capabilities()
        SocialFeedCache.clear()
        SocialDmCache.clear()
        SocialCommentCache.clear()
        SocialProfileCache.clear()
        SocialNotificationCache.clear()
        SocialPhotoClient.clear()
        com.nbp.cobblemon_smartphone.client.gui.PlayerHeads.clear()
        com.nbp.cobblemon_smartphone.client.ui.hd.HdUiPreferences.onSessionCleared()
        CallState.reset()
        NotificationCenter.clear()
        SocialMute.reset()
        MutedPlayers.set(emptyList())
        SocialMutationState.clear()
    }
}
