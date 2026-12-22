package com.nbp.cobblemon_smartphone.client

import com.nbp.cobblemon_smartphone.network.packet.TmCloudTeachResultPacket

/**
 * Client-side cache of the player's TM Cloud contents, updated by `SyncTmCloudPacket`.
 */
object TmCloudClientState {
    data class TeachFeedback(
        val status: TmCloudTeachResultPacket.Status,
        val pokemonName: String,
        val moveName: String,
        val benched: Boolean
    )

    @Volatile
    var blankTmCount: Int = 0
        private set

    @Volatile
    var tmCounts: Map<String, Int> = emptyMap()
        private set

    @Volatile
    var infiniteTmUses: Boolean = false
        private set

    @Volatile
    var loaded: Boolean = false
        private set

    @Volatile
    var revision: Int = 0
        private set

    @Volatile
    private var pendingTeachFeedback: TeachFeedback? = null

    private val localLock = Any()

    fun update(blankCount: Int, counts: Map<String, Int>, infiniteUses: Boolean = false) {
        synchronized(localLock) {
            blankTmCount = blankCount.coerceAtLeast(0)
            tmCounts = LinkedHashMap(counts)
            infiniteTmUses = infiniteUses
            loaded = true
            revision++
        }
    }

    fun pushTeachFeedback(feedback: TeachFeedback) {
        pendingTeachFeedback = feedback
    }

    fun pollTeachFeedback(): TeachFeedback? {
        val current = pendingTeachFeedback ?: return null
        pendingTeachFeedback = null
        return current
    }

    fun clear() {
        synchronized(localLock) {
            blankTmCount = 0
            tmCounts = emptyMap()
            infiniteTmUses = false
            loaded = false
            pendingTeachFeedback = null
            revision++
        }
    }

    fun totalTmCount(): Int = tmCounts.values.sum()

    fun uniqueMoveCount(): Int = tmCounts.size
}
