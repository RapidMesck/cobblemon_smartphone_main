package com.nbp.cobblemon_smartphone.network

import com.cobblemon.mod.common.net.PacketRegisterInfo
import com.nbp.cobblemon_smartphone.network.handler.CallActionHandler
import com.nbp.cobblemon_smartphone.network.handler.CallOfflineHandler
import com.nbp.cobblemon_smartphone.network.handler.CallStateHandler
import com.nbp.cobblemon_smartphone.network.handler.CreatePostHandler
import com.nbp.cobblemon_smartphone.network.handler.DeletePostHandler
import com.nbp.cobblemon_smartphone.network.handler.ExecuteDatapackActionHandler
import com.nbp.cobblemon_smartphone.network.handler.ExecuteDatapackScreenActionHandler
import com.nbp.cobblemon_smartphone.network.handler.FeedPageHandler
import com.nbp.cobblemon_smartphone.network.handler.HealPokemonHandler
import com.nbp.cobblemon_smartphone.network.handler.LikePostHandler
import com.nbp.cobblemon_smartphone.network.handler.MarkThreadReadHandler
import com.nbp.cobblemon_smartphone.network.handler.NewDmHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestFeedPageHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestThreadListHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestThreadPageHandler
import com.nbp.cobblemon_smartphone.network.handler.SendDmHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncThemeHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncUnreadHandler
import com.nbp.cobblemon_smartphone.network.handler.ThreadListHandler
import com.nbp.cobblemon_smartphone.network.handler.ThreadPageHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenCobblenavFishingnavHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenCobblenavPokenavHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenCobbledollarsShopHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenCraftingTableHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenPatchouliBookHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenPCHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenPokedexHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenRctTrainerCardHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenRctTrainerCardScreenHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenAE2TerminalHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenAE2CraftingTerminalHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenRefinedStorageGridHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenTomsStorageTerminalHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenWaystonesWarpStoneHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestBiomeListHandler
import com.nbp.cobblemon_smartphone.network.handler.BiomeListResponseHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestGpsSearchHandler
import com.nbp.cobblemon_smartphone.network.handler.GpsSearchProgressHandler
import com.nbp.cobblemon_smartphone.network.handler.GpsSearchResultHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestStructureListHandler
import com.nbp.cobblemon_smartphone.network.handler.StructureListResponseHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestStructureSearchHandler
import com.nbp.cobblemon_smartphone.network.handler.StructureSearchResultHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestSpeciesDetailHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestSpeciesListHandler
import com.nbp.cobblemon_smartphone.network.handler.SpeciesListResponseHandler
import com.nbp.cobblemon_smartphone.network.handler.SaveActionOrderHandler
import com.nbp.cobblemon_smartphone.network.handler.SaveHiddenActionsHandler
import com.nbp.cobblemon_smartphone.network.handler.SaveQuickActionsHandler
import com.nbp.cobblemon_smartphone.network.handler.SaveThemeHandler
import com.nbp.cobblemon_smartphone.network.handler.MutePlayerHandler
import com.nbp.cobblemon_smartphone.network.handler.SaveSocialMuteHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncMutedPlayersHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncSocialMuteHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncSocialSkinsHandler
import com.nbp.cobblemon_smartphone.network.handler.SpeciesDetailResponseHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncActionOrderHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncDatapackActionsHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncDatapackScreenDataHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncDatapackScreensHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncEnergyConfigHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenDatapackScreenHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestDatapackScreenDataHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncHiddenActionsHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncQuickActionsHandler
import com.nbp.cobblemon_smartphone.network.handler.SocialCapabilitiesHandler
import com.nbp.cobblemon_smartphone.network.handler.SocialMutationResultHandler
import com.nbp.cobblemon_smartphone.network.handler.FeedPostUpdateHandler
import com.nbp.cobblemon_smartphone.network.handler.ThreadSummaryUpdateHandler
import com.nbp.cobblemon_smartphone.network.handler.UploadSocialPhotoHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestSocialPhotoHandler
import com.nbp.cobblemon_smartphone.network.handler.SocialPhotoUploadResultHandler
import com.nbp.cobblemon_smartphone.network.handler.SocialPhotoChunkHandler
import com.nbp.cobblemon_smartphone.network.handler.AddCommentHandler
import com.nbp.cobblemon_smartphone.network.handler.DeleteCommentHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestCommentsHandler
import com.nbp.cobblemon_smartphone.network.handler.CommentsListHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestProfileHandler
import com.nbp.cobblemon_smartphone.network.handler.PinPostHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestProfileListHandler
import com.nbp.cobblemon_smartphone.network.handler.ProfileListResponseHandler
import com.nbp.cobblemon_smartphone.network.handler.UpdateProfileHandler
import com.nbp.cobblemon_smartphone.network.handler.ToggleFollowHandler
import com.nbp.cobblemon_smartphone.network.handler.ProfileResponseHandler
import com.nbp.cobblemon_smartphone.network.handler.RequestNotificationsHandler
import com.nbp.cobblemon_smartphone.network.handler.MarkNotificationReadHandler
import com.nbp.cobblemon_smartphone.network.handler.NotificationListHandler
import com.nbp.cobblemon_smartphone.network.handler.PushNotificationHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenGpsScreenHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenStructureCompassScreenHandler
import com.nbp.cobblemon_smartphone.network.handler.OpenPokeInfoScreenHandler
import com.nbp.cobblemon_smartphone.network.handler.server.OpenEnderChestHandler
import com.nbp.cobblemon_smartphone.network.packet.CallActionPacket
import com.nbp.cobblemon_smartphone.network.packet.CallOfflinePacket
import com.nbp.cobblemon_smartphone.network.packet.CallStatePacket
import com.nbp.cobblemon_smartphone.network.packet.CreatePostPacket
import com.nbp.cobblemon_smartphone.network.packet.DeletePostPacket
import com.nbp.cobblemon_smartphone.network.packet.ExecuteDatapackActionPacket
import com.nbp.cobblemon_smartphone.network.packet.ExecuteDatapackScreenActionPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenDatapackScreenPacket
import com.nbp.cobblemon_smartphone.network.packet.RequestDatapackScreenDataPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncDatapackScreenDataPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncDatapackScreensPacket
import com.nbp.cobblemon_smartphone.network.packet.FeedPagePacket
import com.nbp.cobblemon_smartphone.network.packet.HealPokemonPacket
import com.nbp.cobblemon_smartphone.network.packet.LikePostPacket
import com.nbp.cobblemon_smartphone.network.packet.MarkThreadReadPacket
import com.nbp.cobblemon_smartphone.network.packet.NewDmPacket
import com.nbp.cobblemon_smartphone.network.packet.RequestFeedPagePacket
import com.nbp.cobblemon_smartphone.network.packet.RequestThreadListPacket
import com.nbp.cobblemon_smartphone.network.packet.RequestThreadPagePacket
import com.nbp.cobblemon_smartphone.network.packet.SendDmPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncUnreadPacket
import com.nbp.cobblemon_smartphone.network.packet.ThreadListPacket
import com.nbp.cobblemon_smartphone.network.packet.ThreadPagePacket
import com.nbp.cobblemon_smartphone.network.packet.OpenCobblenavFishingnavPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenCobblenavPokenavPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenCobbledollarsShopPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenCraftingTablePacket
import com.nbp.cobblemon_smartphone.network.packet.OpenPatchouliBookPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenEnderChestPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenPCPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenPokedexPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenRctTrainerCardPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenRctTrainerCardScreenPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenAE2TerminalPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenAE2CraftingTerminalPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenRefinedStorageGridPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenTomsStorageTerminalPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenWaystonesWarpStonePacket
import com.nbp.cobblemon_smartphone.network.packet.RequestBiomeListPacket
import com.nbp.cobblemon_smartphone.network.packet.BiomeListResponsePacket
import com.nbp.cobblemon_smartphone.network.packet.RequestGpsSearchPacket
import com.nbp.cobblemon_smartphone.network.packet.GpsSearchProgressPacket
import com.nbp.cobblemon_smartphone.network.packet.GpsSearchResultPacket
import com.nbp.cobblemon_smartphone.network.packet.RequestStructureListPacket
import com.nbp.cobblemon_smartphone.network.packet.StructureListResponsePacket
import com.nbp.cobblemon_smartphone.network.packet.RequestStructureSearchPacket
import com.nbp.cobblemon_smartphone.network.packet.StructureSearchResultPacket
import com.nbp.cobblemon_smartphone.network.packet.RequestSpeciesDetailPacket
import com.nbp.cobblemon_smartphone.network.packet.RequestSpeciesListPacket
import com.nbp.cobblemon_smartphone.network.packet.SaveActionOrderPacket
import com.nbp.cobblemon_smartphone.network.packet.SaveHiddenActionsPacket
import com.nbp.cobblemon_smartphone.network.packet.SaveQuickActionsPacket
import com.nbp.cobblemon_smartphone.network.packet.SaveThemePacket
import com.nbp.cobblemon_smartphone.network.packet.MutePlayerPacket
import com.nbp.cobblemon_smartphone.network.packet.SaveSocialMutePacket
import com.nbp.cobblemon_smartphone.network.packet.SyncMutedPlayersPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncSocialMutePacket
import com.nbp.cobblemon_smartphone.network.packet.SyncSocialSkinsPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncThemePacket
import com.nbp.cobblemon_smartphone.network.packet.SpeciesDetailResponsePacket
import com.nbp.cobblemon_smartphone.network.packet.SpeciesListResponsePacket
import com.nbp.cobblemon_smartphone.network.packet.SyncActionOrderPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncDatapackActionsPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncEnergyConfigPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncHiddenActionsPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncQuickActionsPacket
import com.nbp.cobblemon_smartphone.network.packet.SocialCapabilitiesPacket
import com.nbp.cobblemon_smartphone.network.packet.SocialMutationResultPacket
import com.nbp.cobblemon_smartphone.network.packet.FeedPostUpdatePacket
import com.nbp.cobblemon_smartphone.network.packet.ThreadSummaryUpdatePacket
import com.nbp.cobblemon_smartphone.network.packet.UploadSocialPhotoPacket
import com.nbp.cobblemon_smartphone.network.packet.RequestSocialPhotoPacket
import com.nbp.cobblemon_smartphone.network.packet.SocialPhotoUploadResultPacket
import com.nbp.cobblemon_smartphone.network.packet.SocialPhotoChunkPacket
import com.nbp.cobblemon_smartphone.network.packet.AddCommentPacket
import com.nbp.cobblemon_smartphone.network.packet.DeleteCommentPacket
import com.nbp.cobblemon_smartphone.network.packet.RequestCommentsPacket
import com.nbp.cobblemon_smartphone.network.packet.CommentsListPacket
import com.nbp.cobblemon_smartphone.network.packet.RequestProfilePacket
import com.nbp.cobblemon_smartphone.network.packet.ProfileResponsePacket
import com.nbp.cobblemon_smartphone.network.packet.UpdateProfilePacket
import com.nbp.cobblemon_smartphone.network.packet.ToggleFollowPacket
import com.nbp.cobblemon_smartphone.network.packet.PinPostPacket
import com.nbp.cobblemon_smartphone.network.packet.RequestProfileListPacket
import com.nbp.cobblemon_smartphone.network.packet.ProfileListResponsePacket
import com.nbp.cobblemon_smartphone.network.packet.RequestNotificationsPacket
import com.nbp.cobblemon_smartphone.network.packet.NotificationListPacket
import com.nbp.cobblemon_smartphone.network.packet.PushNotificationPacket
import com.nbp.cobblemon_smartphone.network.packet.MarkNotificationReadPacket
import com.nbp.cobblemon_smartphone.network.packet.AnswerInvitePacket
import com.nbp.cobblemon_smartphone.network.packet.InviteClosedPacket
import com.nbp.cobblemon_smartphone.network.packet.InvitePacket
import com.nbp.cobblemon_smartphone.network.packet.SmartphoneNoticePacket
import com.nbp.cobblemon_smartphone.network.packet.ChallengeBattlePacket
import com.nbp.cobblemon_smartphone.network.packet.ChallengeTradePacket
import com.nbp.cobblemon_smartphone.network.packet.VotePollPacket
import com.nbp.cobblemon_smartphone.network.packet.ReportContentPacket
import com.nbp.cobblemon_smartphone.network.handler.AnswerInviteHandler
import com.nbp.cobblemon_smartphone.network.handler.InviteClosedHandler
import com.nbp.cobblemon_smartphone.network.handler.InviteHandler
import com.nbp.cobblemon_smartphone.network.handler.SmartphoneNoticeHandler
import com.nbp.cobblemon_smartphone.network.handler.ChallengeBattleHandler
import com.nbp.cobblemon_smartphone.network.handler.ChallengeTradeHandler
import com.nbp.cobblemon_smartphone.network.handler.VotePollHandler
import com.nbp.cobblemon_smartphone.network.handler.ReportContentHandler
import com.nbp.cobblemon_smartphone.network.packet.OpenGpsScreenPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenStructureCompassScreenPacket
import com.nbp.cobblemon_smartphone.network.packet.OpenPokeInfoScreenPacket
import com.nbp.cobblemon_smartphone.network.packet.SetSmartphoneOpenStatePacket
import com.nbp.cobblemon_smartphone.network.packet.SyncRotomEquipStatePacket
import com.nbp.cobblemon_smartphone.network.packet.SyncRotomSocialSessionPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncSmartphoneOpenStatePacket
import com.nbp.cobblemon_smartphone.network.packet.SaveRotomRadarPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncRotomRadarPacket
import com.nbp.cobblemon_smartphone.network.packet.RotomAlertPacket
import com.nbp.cobblemon_smartphone.network.packet.SetRotomScanPriorityPacket
import com.nbp.cobblemon_smartphone.network.packet.CloseRotomDialoguePacket
import com.nbp.cobblemon_smartphone.network.handler.CloseRotomDialogueHandler
import com.nbp.cobblemon_smartphone.network.packet.FuseRotomPacket
import com.nbp.cobblemon_smartphone.network.packet.DefuseRotomPacket
import com.nbp.cobblemon_smartphone.network.handler.FuseRotomHandler
import com.nbp.cobblemon_smartphone.network.handler.DefuseRotomHandler
import com.nbp.cobblemon_smartphone.network.packet.SyncRotomScanPacket
import com.nbp.cobblemon_smartphone.network.packet.RotomScanCompletePacket
import com.nbp.cobblemon_smartphone.network.packet.SyncRotomConfigPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncRotomDialogueClosePacket
import com.nbp.cobblemon_smartphone.network.packet.RotomDroneStatePacket
import com.nbp.cobblemon_smartphone.network.packet.SyncRotomDroneStatePacket
import com.nbp.cobblemon_smartphone.network.handler.RotomDroneStateHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncRotomDroneStateHandler
import com.nbp.cobblemon_smartphone.network.handler.SetSmartwatchHologramHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncSmartwatchConfigHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncSmartwatchHandler
import com.nbp.cobblemon_smartphone.network.packet.SetSmartwatchHologramPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncSmartwatchConfigPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncSmartwatchPacket
import com.nbp.cobblemon_smartphone.network.handler.SetSmartphoneOpenStateHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncRotomEquipStateHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncRotomSocialSessionHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncSmartphoneOpenStateHandler
import com.nbp.cobblemon_smartphone.network.handler.SaveRotomRadarHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncRotomRadarHandler
import com.nbp.cobblemon_smartphone.network.handler.RotomAlertHandler
import com.nbp.cobblemon_smartphone.network.handler.SetRotomScanPriorityHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncRotomScanHandler
import com.nbp.cobblemon_smartphone.network.handler.RotomScanCompleteHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncRotomConfigHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncRotomDialogueCloseHandler
import com.nbp.cobblemon_smartphone.network.packet.SaveSkinPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncSmartphoneSkinsPacket
import com.nbp.cobblemon_smartphone.network.handler.SaveSkinHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncSmartphoneSkinsHandler
import com.nbp.cobblemon_smartphone.network.packet.InstallUpgradePacket
import com.nbp.cobblemon_smartphone.network.packet.InstallUpgradeResultPacket
import com.nbp.cobblemon_smartphone.network.handler.InstallUpgradeHandler
import com.nbp.cobblemon_smartphone.network.handler.InstallUpgradeResultHandler
import com.nbp.cobblemon_smartphone.network.packet.SyncNotesPacket
import com.nbp.cobblemon_smartphone.network.packet.SaveNotesPacket
import com.nbp.cobblemon_smartphone.network.handler.SyncNotesHandler
import com.nbp.cobblemon_smartphone.network.handler.SaveNotesHandler
import com.nbp.cobblemon_smartphone.network.packet.SyncPersonalCalendarPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncServerCalendarPacket
import com.nbp.cobblemon_smartphone.network.packet.SavePersonalCalendarPacket
import com.nbp.cobblemon_smartphone.network.packet.UpsertServerCalendarEventPacket
import com.nbp.cobblemon_smartphone.network.packet.DeleteServerCalendarEventPacket
import com.nbp.cobblemon_smartphone.network.handler.SyncPersonalCalendarHandler
import com.nbp.cobblemon_smartphone.network.handler.SyncServerCalendarHandler
import com.nbp.cobblemon_smartphone.network.handler.SavePersonalCalendarHandler
import com.nbp.cobblemon_smartphone.network.handler.UpsertServerCalendarEventHandler
import com.nbp.cobblemon_smartphone.network.handler.DeleteServerCalendarEventHandler

object CobblemonSmartphoneNetwork {
    val s2cPayloads = generateS2CPacketInfoList()
    val c2sPayloads = generateC2SPacketInfoList()

    private fun generateS2CPacketInfoList(): List<PacketRegisterInfo<*>> {
        val list = mutableListOf<PacketRegisterInfo<*>>()

        list.add(
            PacketRegisterInfo(
                SyncDatapackActionsPacket.ID,
                SyncDatapackActionsPacket::decode,
                SyncDatapackActionsHandler
            )
        )
        list.add(PacketRegisterInfo(SyncSmartphoneOpenStatePacket.ID, SyncSmartphoneOpenStatePacket::decode, SyncSmartphoneOpenStateHandler))
        list.add(PacketRegisterInfo(SyncRotomEquipStatePacket.ID, SyncRotomEquipStatePacket::decode, SyncRotomEquipStateHandler))
        list.add(PacketRegisterInfo(SyncRotomSocialSessionPacket.ID, SyncRotomSocialSessionPacket::decode, SyncRotomSocialSessionHandler))
        list.add(PacketRegisterInfo(SyncActionOrderPacket.ID, SyncActionOrderPacket::decode, SyncActionOrderHandler))
        list.add(
            PacketRegisterInfo(
                SyncHiddenActionsPacket.ID,
                SyncHiddenActionsPacket::decode,
                SyncHiddenActionsHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                SpeciesDetailResponsePacket.ID,
                SpeciesDetailResponsePacket::decode,
                SpeciesDetailResponseHandler
            )
        )
        list.add(PacketRegisterInfo(SpeciesListResponsePacket.ID, SpeciesListResponsePacket::decode, SpeciesListResponseHandler))
        list.add(
            PacketRegisterInfo(
                BiomeListResponsePacket.ID,
                BiomeListResponsePacket::decode,
                BiomeListResponseHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                GpsSearchResultPacket.ID,
                GpsSearchResultPacket::decode,
                GpsSearchResultHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                GpsSearchProgressPacket.ID,
                GpsSearchProgressPacket::decode,
                GpsSearchProgressHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                StructureListResponsePacket.ID,
                StructureListResponsePacket::decode,
                StructureListResponseHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                StructureSearchResultPacket.ID,
                StructureSearchResultPacket::decode,
                StructureSearchResultHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                SyncQuickActionsPacket.ID,
                SyncQuickActionsPacket::decode,
                SyncQuickActionsHandler
            )
        )
        list.add(PacketRegisterInfo(FeedPagePacket.ID, FeedPagePacket::decode, FeedPageHandler))
        list.add(PacketRegisterInfo(ThreadListPacket.ID, ThreadListPacket::decode, ThreadListHandler))
        list.add(PacketRegisterInfo(ThreadPagePacket.ID, ThreadPagePacket::decode, ThreadPageHandler))
        list.add(PacketRegisterInfo(NewDmPacket.ID, NewDmPacket::decode, NewDmHandler))
        list.add(PacketRegisterInfo(SyncUnreadPacket.ID, SyncUnreadPacket::decode, SyncUnreadHandler))
        list.add(
            PacketRegisterInfo(
                OpenRctTrainerCardScreenPacket.ID,
                OpenRctTrainerCardScreenPacket::decode,
                OpenRctTrainerCardScreenHandler
            )
        )
        list.add(PacketRegisterInfo(CallStatePacket.ID, CallStatePacket::decode, CallStateHandler))
        list.add(PacketRegisterInfo(InvitePacket.ID, InvitePacket::decode, InviteHandler))
        list.add(PacketRegisterInfo(InviteClosedPacket.ID, InviteClosedPacket::decode, InviteClosedHandler))
        list.add(PacketRegisterInfo(SmartphoneNoticePacket.ID, SmartphoneNoticePacket::decode, SmartphoneNoticeHandler))
        list.add(PacketRegisterInfo(CallOfflinePacket.ID, CallOfflinePacket::decode, CallOfflineHandler))
        list.add(PacketRegisterInfo(CommentsListPacket.ID, CommentsListPacket::decode, CommentsListHandler))
        list.add(PacketRegisterInfo(ProfileResponsePacket.ID, ProfileResponsePacket::decode, ProfileResponseHandler))
        list.add(PacketRegisterInfo(ProfileListResponsePacket.ID, ProfileListResponsePacket::decode, ProfileListResponseHandler))
        list.add(PacketRegisterInfo(NotificationListPacket.ID, NotificationListPacket::decode, NotificationListHandler))
        list.add(PacketRegisterInfo(PushNotificationPacket.ID, PushNotificationPacket::decode, PushNotificationHandler))
        list.add(PacketRegisterInfo(SocialCapabilitiesPacket.ID, SocialCapabilitiesPacket::decode, SocialCapabilitiesHandler))
        list.add(PacketRegisterInfo(SocialMutationResultPacket.ID, SocialMutationResultPacket::decode, SocialMutationResultHandler))
        list.add(PacketRegisterInfo(FeedPostUpdatePacket.ID, FeedPostUpdatePacket::decode, FeedPostUpdateHandler))
        list.add(PacketRegisterInfo(ThreadSummaryUpdatePacket.ID, ThreadSummaryUpdatePacket::decode, ThreadSummaryUpdateHandler))
        list.add(PacketRegisterInfo(SocialPhotoUploadResultPacket.ID, SocialPhotoUploadResultPacket::decode, SocialPhotoUploadResultHandler))
        list.add(PacketRegisterInfo(SocialPhotoChunkPacket.ID, SocialPhotoChunkPacket::decode, SocialPhotoChunkHandler))
        list.add(PacketRegisterInfo(SyncSocialMutePacket.ID, SyncSocialMutePacket::decode, SyncSocialMuteHandler))
        list.add(PacketRegisterInfo(SyncSocialSkinsPacket.ID, SyncSocialSkinsPacket::decode, SyncSocialSkinsHandler))
        list.add(PacketRegisterInfo(SyncThemePacket.ID, SyncThemePacket::decode, SyncThemeHandler))
        list.add(PacketRegisterInfo(SyncEnergyConfigPacket.ID, SyncEnergyConfigPacket::decode, SyncEnergyConfigHandler))
        list.add(
            PacketRegisterInfo(
                SyncMutedPlayersPacket.ID,
                SyncMutedPlayersPacket::decode,
                SyncMutedPlayersHandler
            )
        )
        list.add(PacketRegisterInfo(OpenGpsScreenPacket.ID, OpenGpsScreenPacket::decode, OpenGpsScreenHandler))
        list.add(PacketRegisterInfo(OpenStructureCompassScreenPacket.ID, OpenStructureCompassScreenPacket::decode, OpenStructureCompassScreenHandler))
        list.add(PacketRegisterInfo(OpenPokeInfoScreenPacket.ID, OpenPokeInfoScreenPacket::decode, OpenPokeInfoScreenHandler))
        list.add(PacketRegisterInfo(SyncRotomRadarPacket.ID, SyncRotomRadarPacket::decode, SyncRotomRadarHandler))
        list.add(PacketRegisterInfo(RotomAlertPacket.ID, RotomAlertPacket::decode, RotomAlertHandler))
        list.add(PacketRegisterInfo(SyncRotomScanPacket.ID, SyncRotomScanPacket::decode, SyncRotomScanHandler))
        list.add(PacketRegisterInfo(RotomScanCompletePacket.ID, RotomScanCompletePacket::decode, RotomScanCompleteHandler))
        list.add(PacketRegisterInfo(SyncRotomConfigPacket.ID, SyncRotomConfigPacket::decode, SyncRotomConfigHandler))
        list.add(PacketRegisterInfo(SyncRotomDialogueClosePacket.ID, SyncRotomDialogueClosePacket::decode, SyncRotomDialogueCloseHandler))
        list.add(PacketRegisterInfo(SyncRotomDroneStatePacket.ID, SyncRotomDroneStatePacket::decode, SyncRotomDroneStateHandler))
        list.add(PacketRegisterInfo(SyncSmartwatchConfigPacket.ID, SyncSmartwatchConfigPacket::decode, SyncSmartwatchConfigHandler))
        list.add(PacketRegisterInfo(SyncSmartwatchPacket.ID, SyncSmartwatchPacket::decode, SyncSmartwatchHandler))
        list.add(PacketRegisterInfo(SyncSmartphoneSkinsPacket.ID, SyncSmartphoneSkinsPacket::decode, SyncSmartphoneSkinsHandler))
        list.add(PacketRegisterInfo(SyncDatapackScreensPacket.ID, SyncDatapackScreensPacket::decode, SyncDatapackScreensHandler))
        list.add(PacketRegisterInfo(SyncDatapackScreenDataPacket.ID, SyncDatapackScreenDataPacket::decode, SyncDatapackScreenDataHandler))
        list.add(PacketRegisterInfo(OpenDatapackScreenPacket.ID, OpenDatapackScreenPacket::decode, OpenDatapackScreenHandler))
        list.add(PacketRegisterInfo(InstallUpgradeResultPacket.ID, InstallUpgradeResultPacket::decode, InstallUpgradeResultHandler))
        list.add(PacketRegisterInfo(SyncNotesPacket.ID, SyncNotesPacket::decode, SyncNotesHandler))
        list.add(PacketRegisterInfo(SyncPersonalCalendarPacket.ID, SyncPersonalCalendarPacket::decode, SyncPersonalCalendarHandler))
        list.add(PacketRegisterInfo(SyncServerCalendarPacket.ID, SyncServerCalendarPacket::decode, SyncServerCalendarHandler))
        list.add(
            PacketRegisterInfo(
                com.nbp.cobblemon_smartphone.network.packet.SyncTmCloudPacket.ID,
                com.nbp.cobblemon_smartphone.network.packet.SyncTmCloudPacket::decode,
                com.nbp.cobblemon_smartphone.network.handler.SyncTmCloudHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                com.nbp.cobblemon_smartphone.network.packet.TmCloudTeachResultPacket.ID,
                com.nbp.cobblemon_smartphone.network.packet.TmCloudTeachResultPacket::decode,
                com.nbp.cobblemon_smartphone.network.handler.TmCloudTeachResultHandler
            )
        )

        return list
    }

    private fun generateC2SPacketInfoList(): List<PacketRegisterInfo<*>> {
        val list = mutableListOf<PacketRegisterInfo<*>>()

        list.add(PacketRegisterInfo(HealPokemonPacket.ID, HealPokemonPacket::decode, HealPokemonHandler))
        list.add(PacketRegisterInfo(OpenPCPacket.ID, OpenPCPacket::decode, OpenPCHandler))
        list.add(PacketRegisterInfo(OpenEnderChestPacket.ID, OpenEnderChestPacket::decode, OpenEnderChestHandler))
        list.add(
            PacketRegisterInfo(
                OpenCobblenavPokenavPacket.ID,
                OpenCobblenavPokenavPacket::decode,
                OpenCobblenavPokenavHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                OpenCobblenavFishingnavPacket.ID,
                OpenCobblenavFishingnavPacket::decode,
                OpenCobblenavFishingnavHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                OpenCobbledollarsShopPacket.ID,
                OpenCobbledollarsShopPacket::decode,
                OpenCobbledollarsShopHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                OpenWaystonesWarpStonePacket.ID,
                OpenWaystonesWarpStonePacket::decode,
                OpenWaystonesWarpStoneHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                OpenTomsStorageTerminalPacket.ID,
                OpenTomsStorageTerminalPacket::decode,
                OpenTomsStorageTerminalHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                OpenRefinedStorageGridPacket.ID,
                OpenRefinedStorageGridPacket::decode,
                OpenRefinedStorageGridHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                OpenAE2TerminalPacket.ID,
                OpenAE2TerminalPacket::decode,
                OpenAE2TerminalHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                OpenAE2CraftingTerminalPacket.ID,
                OpenAE2CraftingTerminalPacket::decode,
                OpenAE2CraftingTerminalHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                OpenRctTrainerCardPacket.ID,
                OpenRctTrainerCardPacket::decode,
                OpenRctTrainerCardHandler
            )
        )
        list.add(PacketRegisterInfo(OpenPokedexPacket.ID, OpenPokedexPacket::decode, OpenPokedexHandler))
        list.add(
            PacketRegisterInfo(
                OpenPatchouliBookPacket.ID,
                OpenPatchouliBookPacket::decode,
                OpenPatchouliBookHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                ExecuteDatapackActionPacket.ID,
                ExecuteDatapackActionPacket::decode,
                ExecuteDatapackActionHandler
            )
        )
        list.add(PacketRegisterInfo(SaveActionOrderPacket.ID, SaveActionOrderPacket::decode, SaveActionOrderHandler))
        list.add(PacketRegisterInfo(SaveThemePacket.ID, SaveThemePacket::decode, SaveThemeHandler))
        list.add(
            PacketRegisterInfo(
                SaveHiddenActionsPacket.ID,
                SaveHiddenActionsPacket::decode,
                SaveHiddenActionsHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                OpenCraftingTablePacket.ID,
                OpenCraftingTablePacket::decode,
                OpenCraftingTableHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                RequestSpeciesDetailPacket.ID,
                RequestSpeciesDetailPacket::decode,
                RequestSpeciesDetailHandler
            )
        )
        list.add(PacketRegisterInfo(RequestSpeciesListPacket.ID, RequestSpeciesListPacket::decode, RequestSpeciesListHandler))
        list.add(
            PacketRegisterInfo(
                RequestBiomeListPacket.ID,
                RequestBiomeListPacket::decode,
                RequestBiomeListHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                RequestGpsSearchPacket.ID,
                RequestGpsSearchPacket::decode,
                RequestGpsSearchHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                RequestStructureListPacket.ID,
                RequestStructureListPacket::decode,
                RequestStructureListHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                RequestStructureSearchPacket.ID,
                RequestStructureSearchPacket::decode,
                RequestStructureSearchHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                SaveQuickActionsPacket.ID,
                SaveQuickActionsPacket::decode,
                SaveQuickActionsHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                RequestFeedPagePacket.ID,
                RequestFeedPagePacket::decode,
                RequestFeedPageHandler
            )
        )
        list.add(PacketRegisterInfo(CreatePostPacket.ID, CreatePostPacket::decode, CreatePostHandler))
        list.add(PacketRegisterInfo(UploadSocialPhotoPacket.ID, UploadSocialPhotoPacket::decode, UploadSocialPhotoHandler))
        list.add(PacketRegisterInfo(RequestSocialPhotoPacket.ID, RequestSocialPhotoPacket::decode, RequestSocialPhotoHandler))
        list.add(PacketRegisterInfo(LikePostPacket.ID, LikePostPacket::decode, LikePostHandler))
        list.add(PacketRegisterInfo(DeletePostPacket.ID, DeletePostPacket::decode, DeletePostHandler))
        list.add(PacketRegisterInfo(AddCommentPacket.ID, AddCommentPacket::decode, AddCommentHandler))
        list.add(PacketRegisterInfo(DeleteCommentPacket.ID, DeleteCommentPacket::decode, DeleteCommentHandler))
        list.add(PacketRegisterInfo(RequestCommentsPacket.ID, RequestCommentsPacket::decode, RequestCommentsHandler))
        list.add(PacketRegisterInfo(RequestProfilePacket.ID, RequestProfilePacket::decode, RequestProfileHandler))
        list.add(PacketRegisterInfo(UpdateProfilePacket.ID, UpdateProfilePacket::decode, UpdateProfileHandler))
        list.add(PacketRegisterInfo(ToggleFollowPacket.ID, ToggleFollowPacket::decode, ToggleFollowHandler))
        list.add(PacketRegisterInfo(PinPostPacket.ID, PinPostPacket::decode, PinPostHandler))
        list.add(PacketRegisterInfo(RequestProfileListPacket.ID, RequestProfileListPacket::decode, RequestProfileListHandler))
        list.add(PacketRegisterInfo(RequestNotificationsPacket.ID, RequestNotificationsPacket::decode, RequestNotificationsHandler))
        list.add(PacketRegisterInfo(MarkNotificationReadPacket.ID, MarkNotificationReadPacket::decode, MarkNotificationReadHandler))
        list.add(
            PacketRegisterInfo(
                RequestThreadListPacket.ID,
                RequestThreadListPacket::decode,
                RequestThreadListHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                RequestThreadPagePacket.ID,
                RequestThreadPagePacket::decode,
                RequestThreadPageHandler
            )
        )
        list.add(PacketRegisterInfo(SendDmPacket.ID, SendDmPacket::decode, SendDmHandler))
        list.add(
            PacketRegisterInfo(
                MarkThreadReadPacket.ID,
                MarkThreadReadPacket::decode,
                MarkThreadReadHandler
            )
        )
        list.add(PacketRegisterInfo(CallActionPacket.ID, CallActionPacket::decode, CallActionHandler))
        list.add(PacketRegisterInfo(SaveSocialMutePacket.ID, SaveSocialMutePacket::decode, SaveSocialMuteHandler))
        list.add(PacketRegisterInfo(MutePlayerPacket.ID, MutePlayerPacket::decode, MutePlayerHandler))
        list.add(PacketRegisterInfo(ChallengeBattlePacket.ID, ChallengeBattlePacket::decode, ChallengeBattleHandler))
        list.add(PacketRegisterInfo(ChallengeTradePacket.ID, ChallengeTradePacket::decode, ChallengeTradeHandler))
        list.add(PacketRegisterInfo(AnswerInvitePacket.ID, AnswerInvitePacket::decode, AnswerInviteHandler))
        list.add(PacketRegisterInfo(VotePollPacket.ID, VotePollPacket::decode, VotePollHandler))
        list.add(PacketRegisterInfo(ReportContentPacket.ID, ReportContentPacket::decode, ReportContentHandler))
        list.add(PacketRegisterInfo(SetSmartphoneOpenStatePacket.ID, SetSmartphoneOpenStatePacket::decode, SetSmartphoneOpenStateHandler))
        list.add(PacketRegisterInfo(SaveRotomRadarPacket.ID, SaveRotomRadarPacket::decode, SaveRotomRadarHandler))
        list.add(PacketRegisterInfo(SetRotomScanPriorityPacket.ID, SetRotomScanPriorityPacket::decode, SetRotomScanPriorityHandler))
        list.add(PacketRegisterInfo(CloseRotomDialoguePacket.ID, CloseRotomDialoguePacket::decode, CloseRotomDialogueHandler))
        list.add(PacketRegisterInfo(FuseRotomPacket.ID, FuseRotomPacket::decode, FuseRotomHandler))
        list.add(PacketRegisterInfo(DefuseRotomPacket.ID, DefuseRotomPacket::decode, DefuseRotomHandler))
        list.add(PacketRegisterInfo(RotomDroneStatePacket.ID, RotomDroneStatePacket::decode, RotomDroneStateHandler))
        list.add(PacketRegisterInfo(SetSmartwatchHologramPacket.ID, SetSmartwatchHologramPacket::decode, SetSmartwatchHologramHandler))
        list.add(PacketRegisterInfo(SaveSkinPacket.ID, SaveSkinPacket::decode, SaveSkinHandler))
        list.add(PacketRegisterInfo(RequestDatapackScreenDataPacket.ID, RequestDatapackScreenDataPacket::decode, RequestDatapackScreenDataHandler))
        list.add(PacketRegisterInfo(ExecuteDatapackScreenActionPacket.ID, ExecuteDatapackScreenActionPacket::decode, ExecuteDatapackScreenActionHandler))
        list.add(PacketRegisterInfo(InstallUpgradePacket.ID, InstallUpgradePacket::decode, InstallUpgradeHandler))
        list.add(PacketRegisterInfo(SaveNotesPacket.ID, SaveNotesPacket::decode, SaveNotesHandler))
        list.add(PacketRegisterInfo(SavePersonalCalendarPacket.ID, SavePersonalCalendarPacket::decode, SavePersonalCalendarHandler))
        list.add(PacketRegisterInfo(UpsertServerCalendarEventPacket.ID, UpsertServerCalendarEventPacket::decode, UpsertServerCalendarEventHandler))
        list.add(PacketRegisterInfo(DeleteServerCalendarEventPacket.ID, DeleteServerCalendarEventPacket::decode, DeleteServerCalendarEventHandler))
        list.add(
            PacketRegisterInfo(
                com.nbp.cobblemon_smartphone.network.packet.OpenTmMachinePacket.ID,
                com.nbp.cobblemon_smartphone.network.packet.OpenTmMachinePacket::decode,
                com.nbp.cobblemon_smartphone.network.handler.OpenTmMachineHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                com.nbp.cobblemon_smartphone.network.packet.RequestTmCloudSyncPacket.ID,
                com.nbp.cobblemon_smartphone.network.packet.RequestTmCloudSyncPacket::decode,
                com.nbp.cobblemon_smartphone.network.handler.RequestTmCloudSyncHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                com.nbp.cobblemon_smartphone.network.packet.TmCloudDepositPacket.ID,
                com.nbp.cobblemon_smartphone.network.packet.TmCloudDepositPacket::decode,
                com.nbp.cobblemon_smartphone.network.handler.TmCloudDepositHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                com.nbp.cobblemon_smartphone.network.packet.TmCloudWithdrawPacket.ID,
                com.nbp.cobblemon_smartphone.network.packet.TmCloudWithdrawPacket::decode,
                com.nbp.cobblemon_smartphone.network.handler.TmCloudWithdrawHandler
            )
        )
        list.add(
            PacketRegisterInfo(
                com.nbp.cobblemon_smartphone.network.packet.TmCloudTeachPacket.ID,
                com.nbp.cobblemon_smartphone.network.packet.TmCloudTeachPacket::decode,
                com.nbp.cobblemon_smartphone.network.handler.TmCloudTeachHandler
            )
        )

        return list
    }
}
