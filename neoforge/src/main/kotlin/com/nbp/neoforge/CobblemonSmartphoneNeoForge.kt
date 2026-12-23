package com.nbp.neoforge

import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.Implementation
import com.nbp.cobblemon_smartphone.api.DatapackActionLoader
import com.nbp.cobblemon_smartphone.client.ResourcePackActivationBehavior
import com.nbp.cobblemon_smartphone.command.SmartphoneCommands
import com.nbp.cobblemon_smartphone.command.SocialCommands
import com.nbp.cobblemon_smartphone.compat.tomsstorage.TomsStorageRemoteSession
import com.nbp.cobblemon_smartphone.item.SmartwatchItem
import com.nbp.cobblemon_smartphone.network.packet.SyncActionOrderPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncedActionData
import com.nbp.cobblemon_smartphone.network.packet.SyncDatapackActionsPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncDatapackScreensPacket
import com.nbp.cobblemon_smartphone.energy.ElectricPokemonCharger
import com.nbp.cobblemon_smartphone.network.packet.SyncEnergyConfigPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncHiddenActionsPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncQuickActionsPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncMutedPlayersPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncSmartwatchConfigPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncSocialMutePacket
import com.nbp.cobblemon_smartphone.network.packet.SyncThemePacket
import com.nbp.cobblemon_smartphone.network.packet.SyncUnreadPacket
import com.nbp.cobblemon_smartphone.network.packet.SocialCapabilitiesPacket
import com.nbp.cobblemon_smartphone.registry.CobblemonSmartphoneGpsItems
import com.nbp.cobblemon_smartphone.registry.CobblemonSmartphoneItems
import com.nbp.cobblemon_smartphone.registry.CobblemonSmartphoneRecipeSerializers
import com.nbp.cobblemon_smartphone.registry.CobblemonSmartphoneSounds
import com.nbp.cobblemon_smartphone.server.RotomServerManager
import com.nbp.cobblemon_smartphone.server.SmartwatchServerManager
import com.nbp.cobblemon_smartphone.social.CallManager
import com.nbp.cobblemon_smartphone.social.SocialData
import com.nbp.cobblemon_smartphone.util.ActionOrderStorage
import com.nbp.cobblemon_smartphone.util.HiddenActionsStorage
import com.nbp.cobblemon_smartphone.util.MutedPlayersStorage
import com.nbp.cobblemon_smartphone.util.QuickActionBindingsStorage
import com.nbp.cobblemon_smartphone.util.SmartphoneHelper
import com.nbp.cobblemon_smartphone.util.SmartwatchHelper
import com.nbp.cobblemon_smartphone.util.SocialMuteStorage
import com.nbp.cobblemon_smartphone.util.ThemeStorage
import com.nbp.neoforge.compat.SmartphoneCompatManager
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.PackLocationInfo
import net.minecraft.server.packs.PackSelectionConfig
import net.minecraft.server.packs.PathPackResources
import net.minecraft.server.packs.repository.BuiltInPackSource
import net.minecraft.server.packs.repository.KnownPack
import net.minecraft.server.packs.repository.Pack
import net.minecraft.server.packs.repository.PackSource
import net.minecraft.server.packs.repository.Pack.Position
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.item.ItemStack
import net.neoforged.fml.common.Mod
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent
import net.neoforged.fml.ModList
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import com.nbp.neoforge.energy.SmartphoneNeoForgeEnergyStorage
import net.neoforged.neoforge.event.AddPackFindersEvent
import net.neoforged.neoforge.event.AddReloadListenerEvent
import net.neoforged.neoforge.event.OnDatapackSyncEvent
import net.neoforged.neoforge.event.RegisterCommandsEvent
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.tick.ServerTickEvent
import net.neoforged.neoforge.registries.RegisterEvent
import thedarkcolour.kotlinforforge.neoforge.forge.MOD_BUS
import java.util.Optional

@Mod(CobblemonSmartphone.ID)
class CobblemonSmartphoneNeoForge : Implementation {
    override val networkManager = CobblemonSmartphoneNeoForgeNetworkManager

    init {
        CobblemonSmartphone.init(this)
        with(MOD_BUS) {
            addListener(networkManager::registerMessages)
            addListener(::onCommonSetup)
            addListener(::onAddPackFinders)
            addListener(::onRegisterCapabilities)
        }

        NeoForge.EVENT_BUS.addListener(::onAddReloadListener)

        NeoForge.EVENT_BUS.addListener<PlayerEvent.PlayerLoggedInEvent> { event ->
            val player = event.entity as? net.minecraft.server.level.ServerPlayer ?: return@addListener
            val data = DatapackActionLoader.getDefinitions().map { def ->
                SyncedActionData(
                    def.id,
                    def.texture.orEmpty(),
                    def.hoverTexture.orEmpty(),
                    def.requireUpgrade,
                    def.requireMod,
                    def.cooldownSeconds,
                    def.patchouliBook,
                    def.openScreen,
                    def.glyph
                )
            }
            SyncDatapackActionsPacket(data).sendToPlayer(player)
            SyncDatapackScreensPacket(com.nbp.cobblemon_smartphone.ui.datapack.DatapackScreenLoader.getSyncPayloads())
                .sendToPlayer(player)
            com.nbp.cobblemon_smartphone.network.packet.SyncSmartphoneSkinsPacket(
                com.nbp.cobblemon_smartphone.skin.DatapackSkinLoader.getSkins()
            ).sendToPlayer(player)
            SyncActionOrderPacket(ActionOrderStorage.read(player)).sendToPlayer(player)
            SyncHiddenActionsPacket(HiddenActionsStorage.read(player)).sendToPlayer(player)
            SyncQuickActionsPacket(QuickActionBindingsStorage.read(player)).sendToPlayer(player)
            com.nbp.cobblemon_smartphone.network.packet.SyncNotesPacket(
                com.nbp.cobblemon_smartphone.util.NotesStorage.read(player)
            ).sendToPlayer(player)
            com.nbp.cobblemon_smartphone.network.packet.SyncPersonalCalendarPacket(
                com.nbp.cobblemon_smartphone.calendar.CalendarPersonalStorage.read(player),
                player.hasPermissions(com.nbp.cobblemon_smartphone.calendar.CalendarServerData.OP_PERMISSION_LEVEL)
            ).sendToPlayer(player)
            player.server?.let { srv ->
                com.nbp.cobblemon_smartphone.network.packet.SyncServerCalendarPacket(
                    com.nbp.cobblemon_smartphone.calendar.CalendarServerData.get(srv).listEvents()
                ).sendToPlayer(player)
            }
            // Cache the player's skin URL on the server so offline face icons survive logout/restarts.
            player.server?.let { srv ->
                com.nbp.cobblemon_smartphone.social.SkinUrlResolver.cacheFromPlayer(srv, player)
                SyncUnreadPacket(SocialData.get(srv).totalUnreadFor(player.uuid)).sendToPlayer(player)
            }
            SyncSocialMutePacket(SocialMuteStorage.readPrefs(player)).sendToPlayer(player)
            SyncMutedPlayersPacket(MutedPlayersStorage.read(player).toList()).sendToPlayer(player)
            val savedTheme = ThemeStorage.read(player)
            if (savedTheme.isNotBlank()) {
                SyncThemePacket(savedTheme).sendToPlayer(player)
            }
            SocialCapabilitiesPacket.fromServerConfig().sendToPlayer(player)
            SyncEnergyConfigPacket.fromServerConfig().sendToPlayer(player)
            com.nbp.cobblemon_smartphone.network.packet.SyncRotomConfigPacket.fromServerConfig().sendToPlayer(player)
            RotomServerManager.onPlayerJoin(player)
            SyncSmartwatchConfigPacket.fromServerConfig().sendToPlayer(player)
            SmartwatchServerManager.onPlayerJoin(player)
        }

        // End any call a player was in when they disconnect, restoring the other side's voice group.
        NeoForge.EVENT_BUS.addListener<PlayerEvent.PlayerLoggedOutEvent> { event ->
            val player = event.entity as? net.minecraft.server.level.ServerPlayer ?: return@addListener
            player.server?.let { CallManager.onLogout(it, player) }
            TomsStorageRemoteSession.onLogout(player)
            RotomServerManager.onPlayerDisconnect(player)
            SmartwatchServerManager.onPlayerDisconnect(player)
            com.nbp.cobblemon_smartphone.server.RotomAutoScannerManager.clearPlayerCooldowns(player.uuid)
            com.nbp.cobblemon_smartphone.social.SmartphoneInteractionManager.onLogout(player)
            com.nbp.cobblemon_smartphone.social.SocialPhotoManager.onPlayerDisconnect(player.uuid)
            player.server?.let { com.nbp.cobblemon_smartphone.social.SkinUrlResolver.cacheFromPlayer(it, player) }
            com.nbp.cobblemon_smartphone.network.handler.RequestGpsSearchHandler.cancelForPlayer(player.uuid)
            com.nbp.cobblemon_smartphone.network.handler.RequestStructureSearchHandler.cancelForPlayer(player.uuid)
            com.nbp.cobblemon_smartphone.ui.datapack.DatapackScreenExecutor.onPlayerDisconnect(player.uuid)
            com.nbp.cobblemon_smartphone.network.handler.ExecuteDatapackActionHandler.onPlayerDisconnect(player.uuid)
            com.nbp.cobblemon_smartphone.tmcloud.TmMachineRemoteSession.onPlayerDisconnect(player.uuid)
        }
        NeoForge.EVENT_BUS.addListener<net.neoforged.neoforge.event.server.ServerStoppingEvent> { _ ->
            CallManager.clearAll()
            com.nbp.cobblemon_smartphone.network.handler.RequestGpsSearchHandler.clearAll()
            com.nbp.cobblemon_smartphone.network.handler.RequestStructureSearchHandler.clearAll()
            RotomServerManager.clearAll()
            SmartwatchServerManager.clearAll()
            com.nbp.cobblemon_smartphone.server.RotomAutoScannerManager.clearAll()
            com.nbp.cobblemon_smartphone.social.SocialPhotoManager.clearAll()
            com.nbp.cobblemon_smartphone.social.SkinUrlResolver.clearAll()
            com.nbp.cobblemon_smartphone.ui.datapack.DatapackScreenExecutor.clearAll()
            com.nbp.cobblemon_smartphone.network.handler.ExecuteDatapackActionHandler.clearAll()
            com.nbp.cobblemon_smartphone.tmcloud.TmMachineRemoteSession.clearAll()
        }

        // Close out the remote-access bypass once the remotely-opened Toms Storage terminal
        // closes. Native NeoForge event - no mixin needed to detect the container closing
        // (the mixin is only for bypassing the held-item range check, see MixinStorageTerminalBlockEntity).
        NeoForge.EVENT_BUS.addListener<PlayerContainerEvent.Close> { event ->
            val player = event.entity as? net.minecraft.server.level.ServerPlayer ?: return@addListener
            TomsStorageRemoteSession.end(player)
        }
        NeoForge.EVENT_BUS.addListener<OnDatapackSyncEvent> { event ->
            val actionData = DatapackActionLoader.getDefinitions().map { def ->
                SyncedActionData(
                    def.id,
                    def.texture.orEmpty(),
                    def.hoverTexture.orEmpty(),
                    def.requireUpgrade,
                    def.requireMod,
                    def.cooldownSeconds,
                    def.patchouliBook,
                    def.openScreen,
                    def.glyph
                )
            }
            val screensPayload = com.nbp.cobblemon_smartphone.ui.datapack.DatapackScreenLoader.getSyncPayloads()
            val skinsPayload = com.nbp.cobblemon_smartphone.skin.DatapackSkinLoader.getSkins()
            event.relevantPlayers.forEach { player ->
                SyncDatapackActionsPacket(actionData).sendToPlayer(player)
                SyncDatapackScreensPacket(screensPayload).sendToPlayer(player)
                com.nbp.cobblemon_smartphone.network.packet.SyncSmartphoneSkinsPacket(skinsPayload).sendToPlayer(player)
            }
        }
        NeoForge.EVENT_BUS.addListener<ServerTickEvent.Post> { event ->
            CallManager.tick(event.server)
            ElectricPokemonCharger.tick(event.server)
            RotomServerManager.tick(event.server)
            SmartwatchServerManager.tick(event.server)
            com.nbp.cobblemon_smartphone.tmcloud.TmMachineRemoteSession.tick(event.server)
            com.nbp.cobblemon_smartphone.network.handler.RequestStructureSearchHandler.tick(event.server)
        }
    }
    
    private fun onCommonSetup(event: FMLCommonSetupEvent) {
        event.enqueueWork {
            // Initialize optional mod compatibility (Curios)
            SmartphoneCompatManager.init()
            SmartphoneHelper.getSmartphoneImpl = { player -> SmartphoneCompatManager.getSmartphone(player) }
            SmartwatchHelper.getWornSmartwatchImpl = { player -> SmartphoneCompatManager.getWornSmartwatch(player) }
            SmartwatchHelper.hasWristSlotImpl = SmartphoneCompatManager::hasWristSlot
        }
    }

    override fun registerItems() {
        with(MOD_BUS) {
            addListener<RegisterEvent> { event ->
                event.register(Registries.ITEM) { helper ->
                    CobblemonSmartphoneItems.register { resourceLocation, item -> helper.register(resourceLocation, item) }
                    CobblemonSmartphoneGpsItems.register { resourceLocation, item -> helper.register(resourceLocation, item) }
                }
            }
            addListener<RegisterEvent> { event ->
                event.register(Registries.CREATIVE_MODE_TAB) { helper ->
                    helper.register(
                        ResourceKey.create(BuiltInRegistries.CREATIVE_MODE_TAB.key(), ResourceLocation.fromNamespaceAndPath(CobblemonSmartphone.ID, "cobblemon_smartphone")),
                        CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.cobblemon_smartphone.smartphone_group"))
                            .icon { ItemStack(CobblemonSmartphoneItems.RED_SMARTPHONE) }
                            .displayItems(CobblemonSmartphoneItems::addToGroup)
                            .build()
                    )
                }
            }
        }
    }

    override fun registerRecipeSerializers() {
        MOD_BUS.addListener<RegisterEvent> { event ->
            event.register(Registries.RECIPE_SERIALIZER) { helper ->
                CobblemonSmartphoneRecipeSerializers.register { resourceLocation, serializer ->
                    helper.register(resourceLocation, serializer)
                }
            }
        }
    }

    override fun registerSounds() {
        MOD_BUS.addListener<RegisterEvent> { event ->
            event.register(Registries.SOUND_EVENT) { helper ->
                CobblemonSmartphoneSounds.register { resourceLocation, sound -> helper.register(resourceLocation, sound) }
            }
        }
    }

    override fun registerCommands() {
        NeoForge.EVENT_BUS.addListener<RegisterCommandsEvent> { event ->
            SocialCommands.register(event.dispatcher)
            SmartphoneCommands.register(event.dispatcher)
        }
    }

    override fun registerReloadListeners() {
        // Handled via AddReloadListenerEvent in init block
    }

    private fun onAddReloadListener(event: AddReloadListenerEvent) {
        event.addListener(DatapackActionLoader)
        event.addListener(com.nbp.cobblemon_smartphone.skin.DatapackSkinLoader)
        event.addListener(com.nbp.cobblemon_smartphone.ui.datapack.DatapackScreenLoader)
    }

    private fun onAddPackFinders(event: AddPackFindersEvent) {
        val modFile = ModList.get().getModContainerById(CobblemonSmartphone.ID).orElse(null)?.modInfo ?: return

        CobblemonSmartphone.builtinPacks
            .filter { it.packType == event.packType }
            .filter { it.neededMods.all(ModList.get()::isLoaded) }
            .forEach {
                val subPath = if (it.packType == net.minecraft.server.packs.PackType.CLIENT_RESOURCES) "resourcepacks" else "datapacks"
                val packLocation = ResourceLocation.fromNamespaceAndPath(CobblemonSmartphone.ID, "$subPath/${it.id}")
                val resourcePath = modFile.owningFile.file.findResource(packLocation.path)

                val required = it.activationBehavior == ResourcePackActivationBehavior.ALWAYS_ENABLED
                val pack = Pack.readMetaAndCreate(
                    PackLocationInfo(
                        "mod/$packLocation",
                        it.displayName,
                        PackSource.BUILT_IN,
                        Optional.of(KnownPack("neoforge", "mod/$packLocation", modFile.version.toString()))
                    ),
                    BuiltInPackSource.fromName { packId -> PathPackResources(packId, resourcePath) },
                    it.packType,
                    PackSelectionConfig(required, Position.TOP, false)
                )

                if (pack == null) {
                    CobblemonSmartphone.LOGGER.error("Failed to register built-in pack {}", it.id)
                    return@forEach
                }

                event.addRepositorySource { consumer -> consumer.accept(pack) }
            }
    }

    private fun onRegisterCapabilities(event: RegisterCapabilitiesEvent) {
        event.registerItem(
            Capabilities.EnergyStorage.ITEM,
            { stack, _ -> SmartphoneNeoForgeEnergyStorage(stack) },
            *CobblemonSmartphoneItems.all().filter { it !is SmartwatchItem }.toTypedArray()
        )
    }
}
