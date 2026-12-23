package com.nbp.cobblemon_smartphone.client.smartwatch

import com.nbp.cobblemon_smartphone.item.SmartwatchItem
import com.nbp.cobblemon_smartphone.network.packet.SmartwatchHologram
import com.nbp.cobblemon_smartphone.network.packet.SyncSmartwatchPacket
import com.nbp.cobblemon_smartphone.util.SmartwatchHelper
import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import java.util.UUID

/** The smartwatches to draw on players: the local one is read directly, the others come from the server. */
object SmartwatchWearers {
    class RemoteWearer {
        private val timeline = WheelTimeline(SmartwatchWheel.OPEN_MILLIS, SmartwatchWheel.CLOSE_MILLIS)
        val highlight = WheelHighlight()

        /** Last watch seen. Kept after it is put away, so the arm can finish going down with it. */
        private var lastWatch: ItemStack = ItemStack.EMPTY
        private var hasWatch = false

        /** Last hologram seen, kept for the closing animation. */
        var hologram: SmartwatchHologram? = null
            private set

        val isOpen: Boolean get() = timeline.isOpen
        val progress: Float get() = timeline.progress(Util.getMillis())
        val watch: ItemStack? get() = lastWatch.takeIf { hasWatch || progress > 0f }
        val isIdle: Boolean get() = !hasWatch && progress <= 0f

        fun apply(packet: SyncSmartwatchPacket) {
            hasWatch = packet.watchColor != null
            packet.watchColor?.let { lastWatch = SmartwatchItem.createColored(it) }
            packet.hologram?.let { hologram = it }
            timeline.set(packet.hologram != null, Util.getMillis())
        }
    }

    private val remotes = HashMap<UUID, RemoteWearer>()
    private var ownWatch: ItemStack? = null

    fun apply(packet: SyncSmartwatchPacket) {
        remotes.getOrPut(packet.playerUuid, ::RemoteWearer).apply(packet)
    }

    fun tick() {
        ownWatch = Minecraft.getInstance().player?.let(SmartwatchHelper::getDisplayedSmartwatch)
        remotes.values.removeIf { it.isIdle }
    }

    fun reset() {
        remotes.clear()
        ownWatch = null
    }

    fun isLocal(player: Player): Boolean = player === Minecraft.getInstance().player

    fun remote(player: Player): RemoteWearer? = remotes[player.uuid]

    /** The watch to draw on the arm of [player], or null. */
    fun watchOf(player: Player): ItemStack? = when {
        !isLocal(player) -> remote(player)?.watch
        SmartwatchWheel.isVisible() -> SmartwatchWheel.watch
        else -> ownWatch
    }

    /** How far [player] has raised the arm with the watch, from 0 to 1. */
    @JvmStatic
    fun armProgress(player: Player): Float =
        if (isLocal(player)) SmartwatchWheel.armProgress() else WheelTimeline.arm(remote(player)?.progress ?: 0f)

    /** The watch goes on the arm that doesn't use the tools. */
    @JvmStatic
    fun watchArm(player: Player): HumanoidArm = player.mainArm.opposite
}
