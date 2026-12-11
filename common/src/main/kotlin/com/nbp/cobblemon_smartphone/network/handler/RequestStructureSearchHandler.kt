package com.nbp.cobblemon_smartphone.network.handler

import com.cobblemon.mod.common.api.net.ServerNetworkPacketHandler
import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.network.PokeInfoRequestLimiter
import com.nbp.cobblemon_smartphone.network.packet.RequestStructureSearchPacket
import com.nbp.cobblemon_smartphone.network.packet.StructureSearchResultPacket
import com.nbp.cobblemon_smartphone.structure.StructureSearchTask
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.levelgen.structure.Structure
import java.util.UUID

/**
 * Runs the structure search server-side (see [StructureSearchTask]) sliced across server ticks so
 * long searches never stall the server thread or trip the Watchdog. At most one active search per
 * player is kept alive (a new request cancels the previous one), and a global cap prevents many
 * simultaneous searches from starving each other.
 */
object RequestStructureSearchHandler : ServerNetworkPacketHandler<RequestStructureSearchPacket> {
    private const val MAX_CONCURRENT_SEARCHES = 8
    private const val TICK_BUDGET_NANOS = 5_000_000L // 5 ms shared across all active searches per tick

    private val limiter = PokeInfoRequestLimiter(400L)

    // Accessed strictly on the server thread (packet server.execute, tick, disconnect, server stop).
    private val activeSearches = LinkedHashMap<UUID, ActiveSearch>()

    private class ActiveSearch(
        val player: ServerPlayer,
        val level: ServerLevel,
        val task: StructureSearchTask
    )

    override fun handle(packet: RequestStructureSearchPacket, server: MinecraftServer, player: ServerPlayer) {
        server.execute {
            if (player.hasDisconnected()) return@execute
            if (!CobblemonSmartphone.config.features.enableStructureCompass) return@execute

            // Cancel any previous search from this player before validating/re-starting.
            activeSearches.remove(player.uuid)?.task?.cancel()

            val level = player.serverLevel()

            if (!com.nbp.cobblemon_smartphone.util.SmartphoneHelper.hasUpgradeOnAnySmartphone(
                    player,
                    "upgrade_structure_compass",
                    "cobblemon_smartphone:structure_compass"
                )
            ) {
                sendResult(player, packet.requestId, StructureSearchResultPacket.Status.ERROR, level)
                return@execute
            }

            if (!limiter.tryAcquire(player.uuid)) {
                sendResult(player, packet.requestId, StructureSearchResultPacket.Status.RATE_LIMITED, level)
                return@execute
            }

            if (activeSearches.size >= MAX_CONCURRENT_SEARCHES) {
                sendResult(player, packet.requestId, StructureSearchResultPacket.Status.RATE_LIMITED, level)
                return@execute
            }

            if (!com.nbp.cobblemon_smartphone.energy.SmartphoneEnergyHelper.checkAndConsumeEnergy(player, "cobblemon_smartphone:structure_compass")) {
                return@execute
            }

            val key = runCatching { ResourceLocation.parse(packet.structureId) }
                .getOrNull()
                ?.let { ResourceKey.create(Registries.STRUCTURE, it) }
            val registry = server.registryAccess().registryOrThrow(Registries.STRUCTURE)
            if (key == null || !registry.containsKey(key)) {
                sendResult(player, packet.requestId, StructureSearchResultPacket.Status.ERROR, level)
                return@execute
            }

            startSearch(player, level, key, packet.requestId)
        }
    }

    /** Steps active structure searches within a bounded per-tick time budget (server thread). */
    fun tick(@Suppress("UNUSED_PARAMETER") server: MinecraftServer) {
        if (activeSearches.isEmpty()) return

        val deadline = System.nanoTime() + TICK_BUDGET_NANOS
        val remaining = activeSearches.size
        var processed = 0

        while (processed < remaining && activeSearches.isNotEmpty()) {
            val iterator = activeSearches.entries.iterator()
            val entry = iterator.next()
            val playerId = entry.key
            val active = entry.value
            iterator.remove()
            processed++

            if (active.player.hasDisconnected() || active.player.serverLevel() !== active.level || active.task.isDone) {
                active.task.cancel()
                continue
            }

            active.task.step(deadline)

            if (!active.task.isDone && !active.player.hasDisconnected() && active.player.serverLevel() === active.level) {
                // Re-insert at the back for fair round-robin scheduling across players.
                activeSearches[playerId] = active
            }

            if (System.nanoTime() >= deadline) {
                break
            }
        }
    }

    fun cancelForPlayer(playerId: UUID) {
        activeSearches.remove(playerId)?.task?.cancel()
    }

    fun clearAll() {
        activeSearches.values.forEach { it.task.cancel() }
        activeSearches.clear()
    }

    private fun startSearch(
        player: ServerPlayer,
        level: ServerLevel,
        key: ResourceKey<Structure>,
        requestId: Long
    ) {
        val cfg = CobblemonSmartphone.config.structureCompass
        val timeoutSeconds = if (cfg.maxSearchTimeSeconds <= 0) 14 else cfg.maxSearchTimeSeconds.coerceAtMost(60)
        val maxSearchTimeMs = timeoutSeconds * 1_000L
        lateinit var task: StructureSearchTask
        task = StructureSearchTask(
            level = level,
            origin = player.blockPosition(),
            targetKey = key,
            searchRadiusChunks = cfg.searchRadiusChunks,
            skipKnownStructures = cfg.skipKnownStructures,
            maxSearchTimeMs = maxSearchTimeMs,
            onFound = { pos ->
                completeSearch(player.uuid, task)
                if (!player.hasDisconnected()) {
                    sendResult(player, requestId, StructureSearchResultPacket.Status.FOUND, level, pos)
                }
            },
            onFinished = { found ->
                completeSearch(player.uuid, task)
                if (!found && !player.hasDisconnected()) {
                    sendResult(player, requestId, StructureSearchResultPacket.Status.NOT_FOUND, level)
                }
            }
        )
        activeSearches[player.uuid] = ActiveSearch(player, level, task)
    }

    private fun completeSearch(playerId: UUID, task: StructureSearchTask) {
        val current = activeSearches[playerId]
        if (current != null && current.task === task) {
            activeSearches.remove(playerId)
        }
    }

    private fun sendResult(
        player: ServerPlayer,
        requestId: Long,
        status: StructureSearchResultPacket.Status,
        level: ServerLevel,
        pos: BlockPos? = null
    ) {
        StructureSearchResultPacket(requestId, status, level.dimension().location().toString(), pos).sendToPlayer(player)
    }
}
