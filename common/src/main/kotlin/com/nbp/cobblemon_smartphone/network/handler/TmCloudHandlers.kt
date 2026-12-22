package com.nbp.cobblemon_smartphone.network.handler

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.api.moves.BenchedMove
import com.cobblemon.mod.common.api.moves.Moves
import com.cobblemon.mod.common.api.net.ClientNetworkPacketHandler
import com.cobblemon.mod.common.api.net.ServerNetworkPacketHandler
import com.cobblemon.mod.common.item.components.TMMoveComponent
import com.cobblemon.mod.common.util.isInBattle
import com.cobblemon.mod.common.util.party
import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.actions.TmCloudAction
import com.nbp.cobblemon_smartphone.actions.TmMachineAction
import com.nbp.cobblemon_smartphone.client.TmCloudClientState
import com.nbp.cobblemon_smartphone.energy.SmartphoneEnergyHelper
import com.nbp.cobblemon_smartphone.network.packet.OpenTmMachinePacket
import com.nbp.cobblemon_smartphone.network.packet.RequestTmCloudSyncPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncTmCloudPacket
import com.nbp.cobblemon_smartphone.network.packet.TmCloudDepositPacket
import com.nbp.cobblemon_smartphone.network.packet.TmCloudTeachPacket
import com.nbp.cobblemon_smartphone.network.packet.TmCloudTeachResultPacket
import com.nbp.cobblemon_smartphone.network.packet.TmCloudWithdrawPacket
import com.nbp.cobblemon_smartphone.tmcloud.TmCloudSavedData
import com.nbp.cobblemon_smartphone.tmcloud.TmMachineRemoteSession
import com.nbp.cobblemon_smartphone.util.SmartphoneHelper
import net.minecraft.client.Minecraft
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundSource
import net.minecraft.world.item.ItemStack

private fun canUseTmCloud(player: ServerPlayer): Boolean {
    if (!player.isAlive || player.isDeadOrDying || player.isSpectator) return false
    if (SmartphoneHelper.getSmartphone(player) == null) return false
    return SmartphoneHelper.hasUpgradeOnAnySmartphone(player, TmCloudAction.UPGRADE_NBT_KEY, TmCloudAction.id)
}

private fun canUseTmMachine(player: ServerPlayer): Boolean {
    if (!player.isAlive || player.isDeadOrDying || player.isSpectator) return false
    if (SmartphoneHelper.getSmartphone(player) == null) return false
    return SmartphoneHelper.hasUpgradeOnAnySmartphone(player, TmMachineAction.UPGRADE_NBT_KEY, TmMachineAction.id)
}

object OpenTmMachineHandler : ServerNetworkPacketHandler<OpenTmMachinePacket> {
    override fun handle(packet: OpenTmMachinePacket, server: MinecraftServer, player: ServerPlayer) {
        server.execute {
            if (!CobblemonSmartphone.config.features.enableTmMachine) return@execute
            if (!canUseTmMachine(player)) return@execute
            if (!SmartphoneEnergyHelper.checkAndConsumeEnergy(player, "cobblemon_smartphone:tm_machine")) return@execute
            TmMachineRemoteSession.open(player)
        }
    }
}

object RequestTmCloudSyncHandler : ServerNetworkPacketHandler<RequestTmCloudSyncPacket> {
    override fun handle(packet: RequestTmCloudSyncPacket, server: MinecraftServer, player: ServerPlayer) {
        server.execute {
            if (!CobblemonSmartphone.config.features.enableTmCloud) return@execute
            if (SmartphoneHelper.getSmartphone(player) == null) return@execute
            if (!SmartphoneHelper.hasUpgradeOnAnySmartphone(player, TmCloudAction.UPGRADE_NBT_KEY, TmCloudAction.id)) return@execute
            SyncTmCloudPacket.fromData(player).sendToPlayer(player)
        }
    }
}

object SyncTmCloudHandler : ClientNetworkPacketHandler<SyncTmCloudPacket> {
    override fun handle(packet: SyncTmCloudPacket, client: Minecraft) {
        client.execute {
            TmCloudClientState.update(packet.blankTmCount, packet.tmCounts, packet.infiniteTmUses)
        }
    }
}

object TmCloudDepositHandler : ServerNetworkPacketHandler<TmCloudDepositPacket> {
    override fun handle(packet: TmCloudDepositPacket, server: MinecraftServer, player: ServerPlayer) {
        server.execute {
            if (!CobblemonSmartphone.config.features.enableTmCloud) return@execute
            if (!canUseTmCloud(player)) return@execute
            val data = TmCloudSavedData.get(server)
            val inv = player.inventory
            var changed = false

            when (packet.mode) {
                TmCloudDepositPacket.Mode.ALL -> {
                    changed = depositBlanks(inv, data, player, all = true) or depositAllTms(inv, data, player, filterMove = null, all = true)
                }
                TmCloudDepositPacket.Mode.ALL_TMS -> {
                    changed = depositAllTms(inv, data, player, filterMove = null, all = true)
                }
                TmCloudDepositPacket.Mode.ALL_BLANKS -> {
                    changed = depositBlanks(inv, data, player, all = true)
                }
                TmCloudDepositPacket.Mode.SINGLE_BLANK -> {
                    changed = depositBlanks(inv, data, player, all = packet.all)
                }
                TmCloudDepositPacket.Mode.SINGLE_MOVE -> {
                    val target = TmCloudSavedData.normalizeMove(packet.moveName)
                    if (target.isNotEmpty()) {
                        changed = depositAllTms(inv, data, player, filterMove = target, all = packet.all)
                    }
                }
            }

            if (changed) {
                player.inventory.setChanged()
                player.containerMenu.broadcastChanges()
            }
            SyncTmCloudPacket.fromData(player).sendToPlayer(player)
        }
    }

    private fun depositBlanks(
        inv: net.minecraft.world.entity.player.Inventory,
        data: TmCloudSavedData,
        player: ServerPlayer,
        all: Boolean
    ): Boolean {
        var deposited = 0
        for (slot in 0 until inv.containerSize) {
            val stack = inv.getItem(slot)
            if (stack.isEmpty || stack.item != CobblemonItems.BLANK_TM) continue
            val take = if (all) stack.count else 1
            val added = data.addBlank(player.uuid, take)
            if (added > 0) {
                stack.shrink(added)
                deposited += added
            }
            if (!all && deposited > 0) break
        }
        return deposited > 0
    }

    private fun depositAllTms(
        inv: net.minecraft.world.entity.player.Inventory,
        data: TmCloudSavedData,
        player: ServerPlayer,
        filterMove: String?,
        all: Boolean
    ): Boolean {
        var deposited = 0
        for (slot in 0 until inv.containerSize) {
            val stack = inv.getItem(slot)
            if (stack.isEmpty || stack.item != CobblemonItems.TECHNICAL_MACHINE) continue
            val move = TMMoveComponent.getTMMove(stack) ?: continue
            val moveKey = TmCloudSavedData.normalizeMove(move.name)
            if (filterMove != null && moveKey != filterMove) continue

            val take = if (all) stack.count else 1
            val added = data.addMove(player.uuid, moveKey, take)
            if (added > 0) {
                stack.shrink(added)
                deposited += added
            }
            if (!all && deposited > 0) break
        }
        return deposited > 0
    }
}

object TmCloudWithdrawHandler : ServerNetworkPacketHandler<TmCloudWithdrawPacket> {
    override fun handle(packet: TmCloudWithdrawPacket, server: MinecraftServer, player: ServerPlayer) {
        server.execute {
            if (!CobblemonSmartphone.config.features.enableTmCloud) return@execute
            if (!canUseTmCloud(player)) return@execute
            val data = TmCloudSavedData.get(server)
            val requestCount = packet.count.coerceIn(1, 64)

            if (packet.isBlank) {
                val available = data.getBlankCount(player.uuid)
                val toGive = requestCount.coerceAtMost(available)
                if (toGive > 0) {
                    val taken = data.removeBlank(player.uuid, toGive)
                    if (taken > 0) {
                        var remaining = taken
                        while (remaining > 0) {
                            val stack = ItemStack(CobblemonItems.BLANK_TM)
                            val chunk = remaining.coerceAtMost(stack.maxStackSize)
                            stack.count = chunk
                            if (!player.inventory.add(stack) && !stack.isEmpty) {
                                player.drop(stack, false)
                            }
                            remaining -= chunk
                        }
                        player.inventory.setChanged()
                        player.containerMenu.broadcastChanges()
                    }
                }
            } else {
                val moveKey = TmCloudSavedData.normalizeMove(packet.moveName)
                val move = Moves.getByName(moveKey) ?: return@execute
                val available = data.getMoveCount(player.uuid, moveKey)
                val toGive = requestCount.coerceAtMost(available)
                if (toGive > 0) {
                    val taken = data.removeMove(player.uuid, moveKey, toGive)
                    if (taken > 0) {
                        var remaining = taken
                        while (remaining > 0) {
                            val stack = TMMoveComponent.createStack(move)
                            val chunk = remaining.coerceAtMost(stack.maxStackSize)
                            stack.count = chunk
                            if (!player.inventory.add(stack) && !stack.isEmpty) {
                                player.drop(stack, false)
                            }
                            remaining -= chunk
                        }
                        player.inventory.setChanged()
                        player.containerMenu.broadcastChanges()
                    }
                }
            }

            SyncTmCloudPacket.fromData(player).sendToPlayer(player)
        }
    }
}

object TmCloudTeachHandler : ServerNetworkPacketHandler<TmCloudTeachPacket> {
    override fun handle(packet: TmCloudTeachPacket, server: MinecraftServer, player: ServerPlayer) {
        server.execute {
            if (!CobblemonSmartphone.config.features.enableTmCloud) return@execute
            if (!canUseTmCloud(player)) return@execute

            val moveKey = TmCloudSavedData.normalizeMove(packet.moveName)
            val moveTemplate = Moves.getByName(moveKey) ?: return@execute

            if (player.isInBattle()) {
                TmCloudTeachResultPacket(
                    status = TmCloudTeachResultPacket.Status.IN_BATTLE,
                    pokemonName = "",
                    moveName = moveKey
                ).sendToPlayer(player)
                return@execute
            }

            val pokemon = player.party()[packet.pokemonUuid]
            if (pokemon == null) {
                TmCloudTeachResultPacket(
                    status = TmCloudTeachResultPacket.Status.POKEMON_NOT_FOUND,
                    pokemonName = "",
                    moveName = moveKey
                ).sendToPlayer(player)
                return@execute
            }

            val pokemonDisplay = pokemon.getDisplayName().string

            if (moveTemplate !in pokemon.form.moves.tmLearnableMoves()) {
                TmCloudTeachResultPacket(
                    status = TmCloudTeachResultPacket.Status.CANNOT_LEARN,
                    pokemonName = pokemonDisplay,
                    moveName = moveKey
                ).sendToPlayer(player)
                return@execute
            }

            if (pokemon.moveSet.getMoveTemplates().contains(moveTemplate) ||
                pokemon.allAccessibleMoves.contains(moveTemplate)
            ) {
                TmCloudTeachResultPacket(
                    status = TmCloudTeachResultPacket.Status.ALREADY_KNOWN,
                    pokemonName = pokemonDisplay,
                    moveName = moveKey
                ).sendToPlayer(player)
                return@execute
            }

            val data = TmCloudSavedData.get(server)
            val hasInCloud = data.getMoveCount(player.uuid, moveKey) > 0
            val invSlot = if (!hasInCloud && packet.useInventoryFallback) {
                findTmSlotInInventory(player, moveKey)
            } else {
                -1
            }

            if (!hasInCloud && invSlot < 0) {
                TmCloudTeachResultPacket(
                    status = TmCloudTeachResultPacket.Status.NOT_OWNED,
                    pokemonName = pokemonDisplay,
                    moveName = moveKey
                ).sendToPlayer(player)
                SyncTmCloudPacket.fromData(player).sendToPlayer(player)
                return@execute
            }

            val shouldConsume = !player.isCreative && !Cobblemon.config.infiniteTmUses
            if (shouldConsume) {
                if (hasInCloud) {
                    if (data.removeMove(player.uuid, moveKey, 1) < 1) {
                        SyncTmCloudPacket.fromData(player).sendToPlayer(player)
                        return@execute
                    }
                } else {
                    val stack = player.inventory.getItem(invSlot)
                    if (stack.isEmpty) {
                        SyncTmCloudPacket.fromData(player).sendToPlayer(player)
                        return@execute
                    }
                    stack.shrink(1)
                    player.inventory.setChanged()
                    player.containerMenu.broadcastChanges()
                }
            }

            val benched = if (pokemon.moveSet.hasSpace()) {
                pokemon.moveSet.add(moveTemplate.create())
                false
            } else {
                pokemon.benchedMoves.add(BenchedMove(moveTemplate, 0))
                true
            }

            player.playNotifySound(CobblemonSounds.TM_USE, SoundSource.MASTER, 1.0f, 1.0f)
            player.playNotifySound(CobblemonSounds.MOVE_LEARN, SoundSource.MASTER, 1.0f, 1.0f)

            SyncTmCloudPacket.fromData(player).sendToPlayer(player)
            TmCloudTeachResultPacket(
                status = TmCloudTeachResultPacket.Status.SUCCESS,
                pokemonName = pokemonDisplay,
                moveName = moveKey,
                benched = benched
            ).sendToPlayer(player)
        }
    }

    private fun findTmSlotInInventory(player: ServerPlayer, moveKey: String): Int {
        val inv = player.inventory
        for (slot in 0 until inv.containerSize) {
            val stack = inv.getItem(slot)
            if (stack.isEmpty || stack.item != CobblemonItems.TECHNICAL_MACHINE) continue
            val move = TMMoveComponent.getTMMove(stack) ?: continue
            if (TmCloudSavedData.normalizeMove(move.name) == moveKey) {
                return slot
            }
        }
        return -1
    }
}

object TmCloudTeachResultHandler : ClientNetworkPacketHandler<TmCloudTeachResultPacket> {
    override fun handle(packet: TmCloudTeachResultPacket, client: Minecraft) {
        client.execute {
            TmCloudClientState.pushTeachFeedback(
                TmCloudClientState.TeachFeedback(
                    status = packet.status,
                    pokemonName = packet.pokemonName,
                    moveName = packet.moveName,
                    benched = packet.benched
                )
            )
        }
    }
}
