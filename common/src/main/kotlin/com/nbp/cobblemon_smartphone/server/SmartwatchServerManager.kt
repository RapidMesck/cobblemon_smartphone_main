package com.nbp.cobblemon_smartphone.server

import com.nbp.cobblemon_smartphone.item.SmartphoneColor
import com.nbp.cobblemon_smartphone.item.getSmartwatchColor
import com.nbp.cobblemon_smartphone.network.packet.SmartwatchHologram
import com.nbp.cobblemon_smartphone.network.packet.SyncSmartwatchPacket
import com.nbp.cobblemon_smartphone.util.SmartwatchHelper
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

/**
 * Tells every player who wears a smartwatch and who has its hologram open.
 *
 * The inventory of other players is unknown to the clients, so the server looks for the watches. Changes
 * are sent at most once per tick, whatever the clients report. Everything here runs on the server thread.
 */
object SmartwatchServerManager {
    /** What the other players see on someone's arm. */
    data class Appearance(val watchColor: SmartphoneColor?, val hologram: SmartwatchHologram?) {
        /** Only the aim moved: a detail that can't be seen from afar. */
        fun differsOnlyInAim(other: Appearance): Boolean =
            watchColor == other.watchColor && hologram != null && other.hologram != null

        companion object {
            val NONE = Appearance(null, null)
        }
    }

    private const val WATCH_CHECK_TICKS = 10
    private const val AIM_DISTANCE = 32.0

    private val holograms = HashMap<UUID, SmartwatchHologram>()
    private val sent = HashMap<UUID, Appearance>()
    private var ticks = 0

    fun onHologramChanged(player: ServerPlayer, hologram: SmartwatchHologram?) {
        if (hologram == null) holograms.remove(player.uuid) else holograms[player.uuid] = hologram
    }

    fun onPlayerJoin(player: ServerPlayer) {
        for ((uuid, appearance) in sent) {
            if (uuid != player.uuid && appearance != Appearance.NONE) packet(uuid, appearance).sendToPlayer(player)
        }
    }

    fun onPlayerDisconnect(player: ServerPlayer) {
        holograms.remove(player.uuid)
        val last = sent.remove(player.uuid) ?: return
        if (last != Appearance.NONE) broadcast(player, last, Appearance.NONE)
    }

    fun clearAll() {
        holograms.clear()
        sent.clear()
        ticks = 0
    }

    fun tick(server: MinecraftServer) {
        val checkAll = ticks++ % WATCH_CHECK_TICKS == 0
        for (player in server.playerList.players) {
            val last = sent[player.uuid] ?: Appearance.NONE
            // Between the checks, only the players whose hologram changed need a new look
            if (!checkAll && holograms[player.uuid] == last.hologram) continue
            val current = appearance(player)
            if (current == last) continue
            sent[player.uuid] = current
            broadcast(player, last, current)
        }
    }

    private fun appearance(player: ServerPlayer): Appearance {
        if (player.isInvisible || player.isSpectator || !player.isAlive) return Appearance.NONE
        val hologram = holograms[player.uuid]
        // Opening the wheel puts the watch on the arm even when it is only carried
        val watch = (if (hologram != null) SmartwatchHelper.getSmartwatch(player) else SmartwatchHelper.getDisplayedSmartwatch(player))
            ?: return Appearance.NONE
        return Appearance(watch.getSmartwatchColor(), hologram)
    }

    private fun broadcast(owner: ServerPlayer, last: Appearance, current: Appearance) {
        val packet = packet(owner.uuid, current)
        val nearbyOnly = current.differsOnlyInAim(last)
        for (other in owner.server.playerList.players) {
            if (other.uuid == owner.uuid) continue
            if (nearbyOnly && (other.level() !== owner.level() || !other.closerThan(owner, AIM_DISTANCE))) continue
            packet.sendToPlayer(other)
        }
    }

    private fun packet(uuid: UUID, appearance: Appearance) =
        SyncSmartwatchPacket(uuid, appearance.watchColor, appearance.hologram)
}
