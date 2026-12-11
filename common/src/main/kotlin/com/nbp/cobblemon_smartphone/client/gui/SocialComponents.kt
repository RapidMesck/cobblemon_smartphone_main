package com.nbp.cobblemon_smartphone.client.gui

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState
import com.nbp.cobblemon_smartphone.client.social.SocialDmCache
import com.nbp.cobblemon_smartphone.client.social.SocialNotificationCache
import com.nbp.cobblemon_smartphone.client.social.SocialEmote
import com.nbp.cobblemon_smartphone.client.social.SocialEmoteRegistry
import com.nbp.cobblemon_smartphone.client.social.SocialPhotoClient
import com.nbp.cobblemon_smartphone.client.ui.hd.ButtonNode
import com.nbp.cobblemon_smartphone.client.ui.hd.ColumnNode
import com.nbp.cobblemon_smartphone.client.ui.hd.HdAlign
import com.nbp.cobblemon_smartphone.client.ui.hd.HdBackground
import com.nbp.cobblemon_smartphone.client.ui.hd.HdBuilder
import com.nbp.cobblemon_smartphone.client.ui.hd.HdCanvas
import com.nbp.cobblemon_smartphone.client.ui.hd.HdColorSpec
import com.nbp.cobblemon_smartphone.client.ui.hd.HdColors
import com.nbp.cobblemon_smartphone.client.ui.hd.HdIconAtlas
import com.nbp.cobblemon_smartphone.client.ui.hd.HdPadding
import com.nbp.cobblemon_smartphone.client.ui.hd.HdSizeSpec
import com.nbp.cobblemon_smartphone.client.ui.hd.HdStateStore
import com.nbp.cobblemon_smartphone.client.ui.hd.HdTextLayout
import com.nbp.cobblemon_smartphone.client.ui.hd.HdUiPreferences
import com.nbp.cobblemon_smartphone.client.ui.hd.TabsNode
import com.nbp.cobblemon_smartphone.social.PokemonAttachment
import com.nbp.cobblemon_smartphone.social.SocialCommentView
import com.nbp.cobblemon_smartphone.social.SocialPollView
import com.nbp.cobblemon_smartphone.social.SocialPostView
import com.nbp.cobblemon_smartphone.theme.SmartphoneThemeColors
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Shared HD UI components reused across every Social screen ([SocialScreen],
 * [SocialPostDetailScreen], [DmThreadScreen], [DmNewScreen]).
 */
object SocialComponents {
    val LIKED_COLOR = HdColorSpec.Fixed(0xFFFF5C9A.toInt())
    val GENDER_MALE_COLOR = HdColorSpec.Fixed(0xFF408CFF.toInt())
    val GENDER_FEMALE_COLOR = HdColorSpec.Fixed(0xFFFF5C9A.toInt())

    private val STAT_LABELS = listOf("HP", "ATK", "DEF", "SPA", "SPD", "SPE")
    private val STAT_COLORS = listOf(
        0xFF2EAD5B.toInt(),
        0xFFE34B4B.toInt(),
        0xFF82C91E.toInt(),
        0xFFFF8C32.toInt(),
        0xFFE0B928.toInt(),
        0xFF3F7FE5.toInt()
    )

    fun lang(key: String): String = Component.translatable("cobblemon_smartphone.social.$key").string

    fun speciesName(id: String): String {
        val loc = ResourceLocation.tryParse(id) ?: return id.substringAfter(':')
        return PokemonSpecies.getByIdentifier(loc)?.name ?: id.substringAfter(':')
    }

    fun relativeTime(timestamp: Long): String {
        val seconds = ((System.currentTimeMillis() - timestamp) / 1000).coerceAtLeast(0)
        return when {
            seconds < 60 -> lang("now")
            seconds < 3600 -> "${seconds / 60}m"
            seconds < 86_400 -> "${seconds / 3600}h"
            else -> "${seconds / 86_400}d"
        }
    }

    fun canDeletePost(post: SocialPostView): Boolean {
        val player = Minecraft.getInstance().player ?: return false
        return post.authorUuid == player.uuid || player.hasPermissions(2)
    }

    fun hasPokemonDetails(attachment: PokemonAttachment): Boolean =
        attachment.ivs.size == 6 ||
            attachment.evs.size == 6 ||
            attachment.ability != null ||
            attachment.nature != null ||
            attachment.types.isNotEmpty()

    fun buildBottomNav(
        builder: HdBuilder,
        activeId: String,
        onSelect: (String) -> Unit
    ) {
        builder.tabs(
            items = listOf(
                TabsNode.TabItem("feed", lang("tab_feed"), HdIconAtlas.Icon.FEED),
                TabsNode.TabItem("discover", "DM+", HdIconAtlas.Icon.SEARCH),
                TabsNode.TabItem("dms", lang("tab_dms"), HdIconAtlas.Icon.MESSAGE, hasBadge = SocialDmCache.unreadTotal > 0),
                TabsNode.TabItem("alerts", lang("tab_notifications"), HdIconAtlas.Icon.BELL, hasBadge = SocialNotificationCache.unreadCount > 0)
            ),
            activeId = activeId,
            style = TabsNode.Style.FLOATING_DOCK,
            onSelect = onSelect
        )
    }

    fun buildPostCard(
        builder: HdBuilder,
        post: SocialPostView,
        colors: SmartphoneThemeColors,
        floatingState: FloatingState,
        onOpenPost: (() -> Unit)? = null,
        onAuthorClick: (() -> Unit)? = null,
        onLikeClick: () -> Unit,
        onCommentClick: () -> Unit,
        onDeleteClick: () -> Unit,
        onReportClick: () -> Unit,
        onHashtagClick: (String) -> Unit,
        onVotePoll: (Int) -> Unit,
        onLoadPhoto: (java.util.UUID) -> Unit,
        onPhotoClick: ((java.util.UUID, Int, Int) -> Unit)? = null,
        isPinned: Boolean = false,
        onPinClick: (() -> Unit)? = null,
        inlineCommentsExpanded: Boolean = false,
        onToggleInlineComments: (() -> Unit)? = null,
        inlineComments: List<SocialCommentView> = emptyList(),
        inlineCommentsLoading: Boolean = false,
        onCommentAuthorClick: ((SocialCommentView) -> Unit)? = null
    ): ColumnNode {
        return builder.card(gap = 7f, padding = HdPadding.all(10f), onClick = onOpenPost) { cb ->
            if (isPinned) {
                cb.row(gap = 4f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { pb ->
                    pb.icon(HdIconAtlas.Icon.STAR_FILLED, size = 9.5f, color = HdColorSpec.Token("content_gold"))
                    pb.text(
                        lang("pinned_post"),
                        size = 7.8f,
                        weight = HdTextLayout.Weight.BOLD,
                        color = HdColorSpec.Token("content_gold")
                    )
                }
            }

            // Header row
            cb.row(gap = 8f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { hb ->
                hb.row(gap = 8f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Weight(1f)) { ab ->
                    if (onAuthorClick != null) {
                        this.onClick = onAuthorClick
                        this.tooltip = Component.translatable("cobblemon_smartphone.tooltip.social_view_profile").string
                    }
                    ab.avatar(post.authorUuid, post.authorName, post.skinUrl, size = 24f)
                    ab.column(gap = 1f, width = HdSizeSpec.Weight(1f)) { nb ->
                        nb.row(gap = 4f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { nameRow ->
                            nameRow.text(post.effectiveAuthorName, size = 10.4f, weight = HdTextLayout.Weight.BOLD, color = HdColorSpec.Token("text_dark"))
                            if (post.hasCustomAuthorDisplayName) {
                                nameRow.text("@${post.authorName}", size = 7.8f, color = HdColorSpec.Token("text_dark_muted"))
                            }
                        }
                        nb.text(
                            post.authorStatus.ifBlank { lang("trainer_role") },
                            size = 7.8f,
                            color = HdColorSpec.Token("text_dark_muted"),
                            socialMarkup = true
                        )
                    }
                }
                hb.text(relativeTime(post.timestamp), size = 8.6f, color = HdColorSpec.Token("text_dark_muted"))
            }

            // Body text
            if (post.text.isNotBlank()) {
                cb.text(
                    text = post.text,
                    size = 9.8f,
                    color = HdColorSpec.Token("text_dark"),
                    wrap = true,
                    socialMarkup = true,
                    onHashtagClick = onHashtagClick
                ) {
                    width = HdSizeSpec.Fill
                }
            }

            // Pokemon attachment
            post.attachment?.let { att ->
                buildPokemonAttachmentBox(cb, att, colors, floatingState)
            }

            // Photo attachment
            post.photo?.let { photo ->
                val maxW = 286f
                val maxH = 128f
                val s = if (photo.width > 0 && photo.height > 0) {
                    min(maxW / photo.width.toFloat(), maxH / photo.height.toFloat())
                } else 1f
                val pw = if (photo.width > 0) (photo.width * s).coerceAtLeast(16f) else maxW
                val ph = if (photo.height > 0) (photo.height * s).coerceAtLeast(16f) else maxH

                val tex = SocialPhotoClient.texture(photo.id)
                if (tex != null) {
                    cb.row(mainAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { pb ->
                        pb.image(tex, pw, ph, radius = 8f, filter = HdCanvas.TextureFilter.LINEAR) {
                            this.borderWidth = 0.8f
                            this.borderColor = HdColorSpec.Token("primary_border")
                            if (onPhotoClick != null) {
                                this.onClick = { onPhotoClick(photo.id, photo.width, photo.height) }
                                this.tooltip = lang("photo_click_zoom")
                            }
                        }
                    }
                } else {
                    if (HdUiPreferences.isAutoLoadSocialPhotos()) {
                        SocialPhotoClient.queueAutoLoad(photo.id)
                    }
                    cb.column(
                        mainAlign = HdAlign.CENTER,
                        crossAlign = HdAlign.CENTER,
                        width = HdSizeSpec.Fill,
                        height = HdSizeSpec.Fixed(ph.coerceAtMost(90f)),
                        background = HdBackground(
                            color = HdColorSpec.Token("surface_alt"),
                            radius = 8f,
                            borderWidth = 0.8f,
                            borderColor = HdColorSpec.Token("primary_border")
                        )
                    ) { pb ->
                        val lbl = lang(if (SocialPhotoClient.isRequested(photo.id)) "photo_loading" else "photo_load")
                        pb.button(lbl, icon = HdIconAtlas.Icon.IMAGE, variant = ButtonNode.Variant.SURFACE, fontSize = 8.8f) {
                            onClick = { onLoadPhoto(photo.id) }
                        }
                    }
                }
            }

            // Poll
            post.poll?.let { poll ->
                buildPollBox(cb, poll, onVotePoll)
            }

            cb.divider()

            // Footer
            cb.row(gap = 6f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { fb ->
                val likeCol = if (post.likedByMe) LIKED_COLOR else HdColorSpec.Token("text_dark_muted")
                val likeBg = if (post.likedByMe) HdColorSpec.Fixed(0x1FFF5C9A) else HdColorSpec.TRANSPARENT
                fb.row(
                    gap = 4f,
                    crossAlign = HdAlign.CENTER,
                    padding = HdPadding.symmetric(horizontal = 6f, vertical = 3f),
                    background = HdBackground(color = likeBg, radius = 9f)
                ) { lb ->
                    this.onClick = onLikeClick
                    this.hoverBackground = HdBackground(color = HdColorSpec.Fixed(0x1A3A96B6), radius = 9f)
                    this.tooltip = Component.translatable("cobblemon_smartphone.tooltip.${if (post.likedByMe) "social_unlike" else "social_like"}").string
                    lb.icon(if (post.likedByMe) HdIconAtlas.Icon.HEART_FILLED else HdIconAtlas.Icon.HEART, size = 12f, color = likeCol)
                    lb.text(post.likeCount.toString(), size = 9.2f, weight = HdTextLayout.Weight.BOLD, color = likeCol)
                }

                val canExpandInline = onToggleInlineComments != null && post.commentCount > 0
                val commentBg = if (inlineCommentsExpanded) HdColorSpec.Token("primary", 0.14f) else HdColorSpec.TRANSPARENT
                val commentCol = if (inlineCommentsExpanded) HdColorSpec.Token("primary") else HdColorSpec.Token("text_dark_muted")
                fb.row(
                    gap = 4f,
                    crossAlign = HdAlign.CENTER,
                    padding = HdPadding.symmetric(horizontal = 6f, vertical = 3f),
                    background = HdBackground(color = commentBg, radius = 9f)
                ) { cm ->
                    this.onClick = if (canExpandInline) onToggleInlineComments else onCommentClick
                    this.hoverBackground = HdBackground(color = HdColorSpec.Fixed(0x1A3A96B6), radius = 9f)
                    this.tooltip = if (canExpandInline) {
                        lang(if (inlineCommentsExpanded) "collapse_comments" else "expand_comments")
                    } else {
                        Component.translatable("cobblemon_smartphone.tooltip.social_comments").string
                    }
                    cm.icon(HdIconAtlas.Icon.MESSAGE, size = 12f, color = commentCol)
                    cm.text(post.commentCount.toString(), size = 9.2f, weight = HdTextLayout.Weight.BOLD, color = commentCol)
                    if (canExpandInline) {
                        cm.icon(
                            if (inlineCommentsExpanded) HdIconAtlas.Icon.CHEVRON_UP else HdIconAtlas.Icon.CHEVRON_DOWN,
                            size = 8.5f,
                            color = commentCol
                        )
                    }
                }

                fb.spacer(weight = 1f)

                if (onPinClick != null) {
                    val pinColor = if (isPinned) HdColorSpec.Token("content_gold") else HdColorSpec.Token("text_dark_muted")
                    fb.row(
                        gap = 3f,
                        crossAlign = HdAlign.CENTER,
                        padding = HdPadding.symmetric(horizontal = 6f, vertical = 3f)
                    ) { pb ->
                        this.onClick = onPinClick
                        this.hoverBackground = HdBackground(color = HdColorSpec.Fixed(0x1AF2C14E), radius = 9f)
                        this.tooltip = lang(if (isPinned) "unpin_post" else "pin_post")
                        pb.icon(
                            if (isPinned) HdIconAtlas.Icon.STAR_FILLED else HdIconAtlas.Icon.STAR,
                            size = 11f,
                            color = pinColor
                        )
                    }
                }

                if (canDeletePost(post)) {
                    fb.row(
                        gap = 3f,
                        crossAlign = HdAlign.CENTER,
                        padding = HdPadding.symmetric(horizontal = 6f, vertical = 3f)
                    ) { db ->
                        this.onClick = onDeleteClick
                        this.hoverBackground = HdBackground(color = HdColorSpec.Fixed(0x1AEF4444), radius = 9f)
                        this.tooltip = Component.translatable("cobblemon_smartphone.tooltip.social_delete").string
                        db.icon(HdIconAtlas.Icon.TRASH, size = 11f, color = HdColorSpec.Token("text_dark_muted"))
                        db.text(lang("delete"), size = 8.8f, weight = HdTextLayout.Weight.BOLD, color = HdColorSpec.Token("text_dark_muted"))
                    }
                } else {
                    fb.row(
                        padding = HdPadding.symmetric(horizontal = 6f, vertical = 3f)
                    ) { rb ->
                        this.onClick = onReportClick
                        this.hoverBackground = HdBackground(color = HdColorSpec.Fixed(0x1AEF4444), radius = 9f)
                        this.tooltip = Component.translatable("cobblemon_smartphone.tooltip.social_report").string
                        rb.icon(HdIconAtlas.Icon.FLAG, size = 11.5f, color = HdColorSpec.Token("text_dark_muted"))
                    }
                }
            }

            // Inline collapsible comments preview
            if (inlineCommentsExpanded) {
                cb.column(
                    gap = 5f,
                    padding = HdPadding.all(7f),
                    width = HdSizeSpec.Fill,
                    background = HdBackground(
                        color = HdColorSpec.Token("surface_alt"),
                        radius = 8f,
                        borderWidth = 0.7f,
                        borderColor = HdColorSpec.Token("primary_border", 0.5f)
                    )
                ) { ic ->
                    if (inlineCommentsLoading && inlineComments.isEmpty()) {
                        ic.text(lang("loading"), size = 8.4f, color = HdColorSpec.Token("text_dark_muted"))
                    } else if (inlineComments.isEmpty()) {
                        ic.text(lang("no_comments"), size = 8.4f, color = HdColorSpec.Token("text_dark_muted"))
                    } else {
                        inlineComments.forEachIndexed { idx, comment ->
                            if (idx > 0) {
                                ic.divider(thickness = 0.5f, color = HdColorSpec.Token("primary_border", 0.3f))
                            }
                            ic.column(gap = 2f, width = HdSizeSpec.Fill) { cc ->
                                cc.row(gap = 5f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { ch ->
                                    ch.row(gap = 5f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Weight(1f)) { ca ->
                                        if (onCommentAuthorClick != null) {
                                            this.onClick = { onCommentAuthorClick(comment) }
                                            this.tooltip = Component.translatable("cobblemon_smartphone.tooltip.social_view_profile").string
                                        }
                                        ca.avatar(comment.authorUuid, comment.authorName, comment.skinUrl, size = 15f)
                                        ca.text(
                                            comment.effectiveAuthorName,
                                            size = 8.6f,
                                            weight = HdTextLayout.Weight.BOLD,
                                            color = HdColorSpec.Token("text_dark")
                                        )
                                        if (comment.hasCustomAuthorDisplayName) {
                                            ca.text("@${comment.authorName}", size = 7.2f, color = HdColorSpec.Token("text_dark_muted"))
                                        }
                                    }
                                    ch.text(relativeTime(comment.timestamp), size = 7.4f, color = HdColorSpec.Token("text_dark_muted"))
                                }
                                cc.text(
                                    comment.text,
                                    size = 8.6f,
                                    color = HdColorSpec.Token("text_dark"),
                                    wrap = true,
                                    socialMarkup = true
                                ) {
                                    width = HdSizeSpec.Fill
                                }
                            }
                        }
                    }

                    if (onOpenPost != null) {
                        ic.row(mainAlign = HdAlign.END, width = HdSizeSpec.Fill) { footerRow ->
                            footerRow.button(
                                lang("reply_or_view_post"),
                                variant = ButtonNode.Variant.GHOST,
                                fontSize = 7.8f,
                                radius = 6f
                            ) {
                                padding = HdPadding.symmetric(horizontal = 6f, vertical = 2.5f)
                                onClick = onOpenPost
                            }
                        }
                    }
                }
            }
        }
    }

    fun buildPokemonAttachmentBox(
        builder: HdBuilder,
        attachment: PokemonAttachment,
        colors: SmartphoneThemeColors,
        floatingState: FloatingState,
        compact: Boolean = false
    ) {
        val boxSize = if (compact) 44f else 54f
        val hasIvs = attachment.ivs.size == 6
        val hasEvs = attachment.evs.size == 6

        builder.column(
            gap = if (compact) 4f else 5f,
            padding = HdPadding.all(if (compact) 5f else 6f),
            width = HdSizeSpec.Fill,
            background = HdBackground(
                color = HdColorSpec.Token("surface_alt"),
                radius = 9f,
                borderWidth = 0.8f,
                borderColor = HdColorSpec.Token("primary_border")
            )
        ) { card ->
            card.row(
                gap = if (compact) 7f else 9f,
                crossAlign = HdAlign.CENTER,
                width = HdSizeSpec.Fill
            ) { rb ->
                // Model box
                rb.stack(
                    hAlign = HdAlign.CENTER,
                    vAlign = HdAlign.CENTER,
                    width = HdSizeSpec.Fixed(boxSize),
                    height = HdSizeSpec.Fixed(boxSize)
                ) { sb ->
                    this.background = HdBackground(
                        color = HdColorSpec.Fixed(HdColors.mix(colors.headerNavy, colors.primary, 0.35f)),
                        radius = 8f,
                        borderWidth = 0.7f,
                        borderColor = HdColorSpec.Fixed(0x33FFFFFF)
                    )
                    sb.pokemonView(
                        speciesId = attachment.species,
                        aspects = attachment.aspects,
                        size = boxSize - 2f,
                        floatingState = floatingState
                    )
                }

                rb.column(gap = if (compact) 2f else 2.5f, width = HdSizeSpec.Weight(1f)) { ib ->
                    ib.row(gap = 4f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { topRow ->
                        val speciesLabel = speciesName(attachment.species)
                        val fullName = attachment.nickname?.let { "$it ($speciesLabel)" } ?: speciesLabel
                        topRow.text(
                            fullName,
                            size = if (compact) 9.2f else 10.0f,
                            weight = HdTextLayout.Weight.BOLD,
                            color = HdColorSpec.Token("text_dark")
                        ) {
                            width = HdSizeSpec.Weight(1f)
                        }
                        when (attachment.gender?.uppercase()) {
                            "MALE" -> topRow.text("♂", size = 10.2f, weight = HdTextLayout.Weight.BOLD, color = GENDER_MALE_COLOR)
                            "FEMALE" -> topRow.text("♀", size = 10.2f, weight = HdTextLayout.Weight.BOLD, color = GENDER_FEMALE_COLOR)
                        }
                    }

                    ib.row(gap = 4f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { metaRow ->
                        metaRow.text(
                            "Lv. ${attachment.level}",
                            size = if (compact) 8.0f else 8.6f,
                            weight = HdTextLayout.Weight.MEDIUM,
                            color = HdColorSpec.Token("text_dark_muted")
                        )
                        attachment.types.forEach { type ->
                            metaRow.row(
                                padding = HdPadding.symmetric(horizontal = if (compact) 4f else 5f, vertical = 1f),
                                background = HdBackground(
                                    color = HdColorSpec.Fixed(PokeInfoDetailScreen.typeColor(type)),
                                    radius = 4f
                                )
                            ) { pill ->
                                pill.text(
                                    text = Component.translatable("cobblemon.type.${type.lowercase()}").string,
                                    size = if (compact) 6.8f else 7.2f,
                                    weight = HdTextLayout.Weight.BOLD,
                                    color = HdColorSpec.Fixed(0xFFFFFFFF.toInt())
                                )
                            }
                        }
                    }

                    attachment.ability?.let { ab ->
                        ib.text(
                            "${lang("ability")}: ${Component.translatable(ab).string}",
                            size = if (compact) 7.4f else 8.0f,
                            color = HdColorSpec.Token("text_dark_muted"),
                            wrap = true
                        ) {
                            width = HdSizeSpec.Fill
                        }
                    }
                    attachment.nature?.let { nat ->
                        ib.text(
                            "${lang("nature")}: ${Component.translatable(nat).string}",
                            size = if (compact) 7.4f else 8.0f,
                            color = HdColorSpec.Token("text_dark_muted"),
                            wrap = true
                        ) {
                            width = HdSizeSpec.Fill
                        }
                    }
                }
            }

            if (hasIvs || hasEvs) {
                card.divider()
                val labelW = if (compact) 18f else 22f
                val statHeaderSize = if (compact) 7.0f else 7.6f
                val statValSize = if (compact) 7.4f else 8.0f
                card.column(gap = 2f, width = HdSizeSpec.Fill) { statsCol ->
                    statsCol.row(gap = 2f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { sr ->
                        sr.spacer(w = labelW)
                        STAT_LABELS.forEachIndexed { idx, stat ->
                            sr.text(
                                stat,
                                size = statHeaderSize,
                                weight = HdTextLayout.Weight.BOLD,
                                color = HdColorSpec.Fixed(STAT_COLORS[idx]),
                                align = HdAlign.CENTER
                            ) {
                                width = HdSizeSpec.Weight(1f)
                            }
                        }
                    }
                    if (hasIvs) {
                        statsCol.row(gap = 2f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { ir ->
                            ir.text("IV", size = statValSize, weight = HdTextLayout.Weight.BOLD, color = HdColorSpec.Token("text_dark")) {
                                width = HdSizeSpec.Fixed(labelW)
                            }
                            attachment.ivs.take(6).forEachIndexed { idx, v ->
                                ir.text(
                                    v.toString(),
                                    size = statValSize,
                                    weight = HdTextLayout.Weight.BOLD,
                                    color = HdColorSpec.Fixed(STAT_COLORS[idx]),
                                    align = HdAlign.CENTER
                                ) {
                                    width = HdSizeSpec.Weight(1f)
                                }
                            }
                        }
                    }
                    if (hasEvs) {
                        statsCol.row(gap = 2f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { er ->
                            er.text("EV", size = statValSize, weight = HdTextLayout.Weight.BOLD, color = HdColorSpec.Token("text_dark")) {
                                width = HdSizeSpec.Fixed(labelW)
                            }
                            attachment.evs.take(6).forEachIndexed { idx, v ->
                                er.text(
                                    v.toString(),
                                    size = statValSize,
                                    weight = HdTextLayout.Weight.BOLD,
                                    color = HdColorSpec.Fixed(STAT_COLORS[idx]),
                                    align = HdAlign.CENTER
                                ) {
                                    width = HdSizeSpec.Weight(1f)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun buildPollBox(
        builder: HdBuilder,
        poll: SocialPollView,
        onVote: (Int) -> Unit
    ) {
        builder.column(
            gap = 5f,
            padding = HdPadding.all(9f),
            width = HdSizeSpec.Fill,
            background = HdBackground(
                color = HdColorSpec.Token("surface_alt"),
                radius = 9f,
                borderWidth = 0.8f,
                borderColor = HdColorSpec.Token("primary_border")
            )
        ) { pb ->
            pb.text(poll.question, size = 9.6f, weight = HdTextLayout.Weight.BOLD, color = HdColorSpec.Token("text_dark"), wrap = true) {
                width = HdSizeSpec.Fill
            }

            val hasVoted = poll.userVotedOption != null
            val total = poll.totalVotes

            poll.options.forEachIndexed { idx, optText ->
                val isMyVote = poll.userVotedOption == idx
                val count = poll.voteCounts.getOrElse(idx) { 0 }
                val pct = if (total > 0) count.toFloat() / total else 0f
                val pctStr = "${(pct * 100f).roundToInt()}%"

                if (!hasVoted) {
                    pb.button(optText, variant = ButtonNode.Variant.SURFACE, fontSize = 9.2f, radius = 7f) {
                        width = HdSizeSpec.Fill
                        padding = HdPadding.symmetric(horizontal = 8f, vertical = 4.5f)
                        onClick = { onVote(idx) }
                    }
                } else {
                    val borderCol = if (isMyVote) HdColorSpec.Token("gold") else HdColorSpec.Token("primary_border")
                    pb.stack(
                        hAlign = HdAlign.START,
                        vAlign = HdAlign.CENTER,
                        width = HdSizeSpec.Fill
                    ) { ob ->
                        this.height = HdSizeSpec.Fixed(21f)
                        this.background = HdBackground(
                            color = HdColorSpec.Token("surface"),
                            radius = 7f,
                            borderWidth = if (isMyVote) 1.1f else 0.7f,
                            borderColor = borderCol
                        )
                        this.onClick = { onVote(idx) }

                        if (pct > 0f) {
                            ob.progressBar(pct, height = 20f) {
                                this.trackColor = HdColorSpec.TRANSPARENT
                                this.borderColor = HdColorSpec.TRANSPARENT
                                this.fillColor = HdColorSpec.Token(if (isMyVote) "primary" else "primary_border", alpha = if (isMyVote) 0.34f else 0.20f)
                                this.radius = 6.5f
                            }
                        }

                        ob.row(
                            gap = 4f,
                            crossAlign = HdAlign.CENTER,
                            padding = HdPadding.symmetric(horizontal = 7f),
                            width = HdSizeSpec.Fill
                        ) { lr ->
                            if (isMyVote) {
                                lr.icon(HdIconAtlas.Icon.CHECK, size = 10.5f, color = HdColorSpec.Token("content_gold"))
                            }
                            lr.text(
                                optText,
                                size = 9.2f,
                                weight = if (isMyVote) HdTextLayout.Weight.BOLD else HdTextLayout.Weight.REGULAR,
                                color = HdColorSpec.Token("text_dark")
                            ) {
                                width = HdSizeSpec.Weight(1f)
                            }
                            lr.text(
                                "$pctStr ($count)",
                                size = 8.2f,
                                weight = HdTextLayout.Weight.BOLD,
                                color = if (isMyVote) HdColorSpec.Token("content_gold") else HdColorSpec.Token("text_dark_muted")
                            )
                        }
                    }
                }
            }

            pb.text("${poll.totalVotes} ${lang("poll_votes")}", size = 8.2f, color = HdColorSpec.Token("text_dark_muted"))
        }
    }

    /**
     * Inserts [emote]'s shortcode into [inputId] at the current cursor position and refocuses the field.
     */
    fun insertEmoteIntoInput(
        stateStore: HdStateStore,
        inputId: String,
        emote: SocialEmote,
        maxLength: Int
    ): Boolean {
        val st = stateStore.input(inputId)
        val ok = st.insertText(emote.insertValue, maxLength)
        if (ok) {
            stateStore.focusedId = inputId
        }
        return ok
    }

    /**
     * Reusable collapsible emoji & custom emote picker panel with category tabs, search bar,
     * and animated sprite grid.
     */
    fun buildEmotePicker(
        parent: HdBuilder,
        stateStore: HdStateStore,
        pickerId: String,
        onSelect: (SocialEmote) -> Unit,
        maxHeightDp: Float = 104f,
        columns: Int = 7
    ) {
        val catStateKey = "emote_cat_$pickerId"
        val searchInputId = "emote_search_$pickerId"
        val scrollId = "emote_scroll_$pickerId"
        val categories = listOf(SocialEmoteRegistry.CATEGORY_ALL) + SocialEmoteRegistry.categories()
        var activeCat = stateStore.getValue(catStateKey, SocialEmoteRegistry.CATEGORY_FACES)
        if (activeCat !in categories) {
            activeCat = SocialEmoteRegistry.CATEGORY_ALL
        }
        val query = stateStore.getInputText(searchInputId)
        // When user types a search query, search across ALL categories automatically
        val emotes = SocialEmoteRegistry.search(
            query,
            if (query.isNotBlank()) SocialEmoteRegistry.CATEGORY_ALL else activeCat
        )

        parent.column(
            gap = 5f,
            padding = HdPadding.all(6f),
            width = HdSizeSpec.Fill,
            background = HdBackground(
                color = HdColorSpec.Token("surface"),
                radius = 10f,
                borderWidth = 0.85f,
                borderColor = HdColorSpec.Token("primary_border"),
                shadowBlur = 5f,
                shadowOffsetY = 2f,
                shadowColor = HdColorSpec.Fixed(0x24000000)
            )
        ) { card ->
            // Category icon tabs row (fits all categories cleanly with tooltips)
            card.row(gap = 2.5f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { catRow ->
                categories.take(8).forEach { cat ->
                    val isSelected = cat == activeCat && query.isBlank()
                    val label = emoteCategoryLabel(cat)
                    val iconGlyph = emoteCategoryIcon(cat)
                    catRow.row(
                        mainAlign = HdAlign.CENTER,
                        crossAlign = HdAlign.CENTER,
                        padding = HdPadding.symmetric(horizontal = 3f, vertical = 2.5f),
                        background = HdBackground(
                            color = if (isSelected) HdColorSpec.Token("primary") else HdColorSpec.Token("surface_alt"),
                            radius = 7f,
                            borderWidth = 0.7f,
                            borderColor = if (isSelected) HdColorSpec.Token("primary") else HdColorSpec.Token("primary_border")
                        )
                    ) { pill ->
                        this.width = HdSizeSpec.Weight(1f)
                        this.tooltip = label
                        this.onClick = {
                            stateStore.setValue(catStateKey, cat)
                            stateStore.scroll(scrollId).offset = 0f
                        }
                        if (iconGlyph != null) {
                            pill.text(
                                text = iconGlyph,
                                size = 10.5f,
                                color = if (isSelected) HdColorSpec.Token("text_primary") else HdColorSpec.Token("text_dark"),
                                align = HdAlign.CENTER
                            )
                        } else {
                            pill.text(
                                text = label.take(3),
                                size = 7f,
                                weight = if (isSelected) HdTextLayout.Weight.BOLD else HdTextLayout.Weight.MEDIUM,
                                color = if (isSelected) HdColorSpec.Token("text_primary") else HdColorSpec.Token("text_dark"),
                                align = HdAlign.CENTER
                            )
                        }
                    }
                }
            }

            // Quick search bar
            card.textInput(
                inputId = searchInputId,
                placeholder = lang("emote_search_placeholder"),
                maxLength = 32
            ) {
                width = HdSizeSpec.Fill
                fontSizeDp = 8.4f
                padding = HdPadding.symmetric(horizontal = 7f, vertical = 3.5f)
                radius = 7f
            }

            // Virtualized emote grid inside a fixed-height scroll area (smooth for 1,300+ emojis)
            val rowH = 22f
            val rowGap = 3f
            val rowStep = rowH + rowGap
            val totalRows = (emotes.size + columns - 1) / columns
            val scrollOffset = stateStore.scroll(scrollId).offset.coerceAtLeast(0f)
            val firstRow = ((scrollOffset / rowStep).toInt() - 1).coerceAtLeast(0)
            val visibleRows = (maxHeightDp / rowStep).toInt() + 3
            val lastRow = (firstRow + visibleRows).coerceAtMost((totalRows - 1).coerceAtLeast(0))

            card.scroll(
                scrollId = scrollId,
                gap = 0f,
                padding = HdPadding.symmetric(horizontal = 2f, vertical = 2f)
            ) { sb ->
                if (emotes.isEmpty()) {
                    sb.text(
                        text = lang("emote_none"),
                        size = 8.4f,
                        color = HdColorSpec.Token("text_dark_muted"),
                        align = HdAlign.CENTER
                    ) {
                        width = HdSizeSpec.Fill
                        padding = HdPadding.symmetric(vertical = 18f)
                    }
                } else {
                    val topPad = firstRow * rowStep
                    if (topPad > 0f) {
                        sb.spacer(h = topPad)
                    }
                    for (rowIdx in firstRow..lastRow) {
                        val start = rowIdx * columns
                        val end = (start + columns).coerceAtMost(emotes.size)
                        sb.row(
                            gap = 3f,
                            crossAlign = HdAlign.CENTER,
                            width = HdSizeSpec.Fill
                        ) { rowNode ->
                            this.height = HdSizeSpec.Fixed(rowH)
                            for (i in start until end) {
                                val emote = emotes[i]
                                rowNode.row(
                                    mainAlign = HdAlign.CENTER,
                                    crossAlign = HdAlign.CENTER,
                                    padding = HdPadding.all(2f),
                                    background = HdBackground(
                                        color = HdColorSpec.TRANSPARENT,
                                        radius = 6f
                                    )
                                ) { cell ->
                                    this.width = HdSizeSpec.Weight(1f)
                                    this.height = HdSizeSpec.Fixed(rowH)
                                    this.hoverBackground = HdBackground(
                                        color = HdColorSpec.Token("surface_hover"),
                                        radius = 6f,
                                        borderWidth = 0.7f,
                                        borderColor = HdColorSpec.Token("primary_border")
                                    )
                                    this.tooltip = "${emote.label} (${emote.shortcode})"
                                    this.onClick = { onSelect(emote) }
                                    val tex = emote.texture
                                    if (tex != null) {
                                        val (v0, v1) = emote.currentFrameV()
                                        cell.image(tex, 16f, 16f, filter = HdCanvas.TextureFilter.LINEAR) {
                                            this.v0 = v0
                                            this.v1 = v1
                                        }
                                    } else if (emote.glyph != null) {
                                        cell.text(
                                            text = emote.glyph,
                                            size = 13f,
                                            color = HdColorSpec.Token("text_dark"),
                                            align = HdAlign.CENTER
                                        )
                                    }
                                }
                            }
                            // Pad incomplete final row so cells stay evenly aligned
                            for (pad in (end - start) until columns) {
                                rowNode.spacer(weight = 1f)
                            }
                        }
                        if (rowIdx < lastRow) {
                            sb.spacer(h = rowGap)
                        }
                    }
                    val remainingRows = (totalRows - 1 - lastRow).coerceAtLeast(0)
                    if (remainingRows > 0) {
                        sb.spacer(h = remainingRows * rowStep)
                    }
                }
            }.apply {
                height = HdSizeSpec.Fixed(maxHeightDp)
            }
        }
    }

    private fun emoteCategoryIcon(category: String): String? = when (category) {
        SocialEmoteRegistry.CATEGORY_ALL -> "🌐"
        SocialEmoteRegistry.CATEGORY_FACES -> "😀"
        SocialEmoteRegistry.CATEGORY_FOOD -> "🍎"
        SocialEmoteRegistry.CATEGORY_NATURE -> "🐾"
        SocialEmoteRegistry.CATEGORY_ACTIVITIES -> "⚽"
        SocialEmoteRegistry.CATEGORY_OBJECTS -> "💡"
        SocialEmoteRegistry.CATEGORY_SYMBOLS -> "❤️"
        SocialEmoteRegistry.CATEGORY_CUSTOM -> "⭐"
        else -> null
    }

    private fun emoteCategoryLabel(category: String): String = when (category) {
        SocialEmoteRegistry.CATEGORY_ALL -> lang("emote_cat_all")
        SocialEmoteRegistry.CATEGORY_FACES -> lang("emote_cat_faces")
        SocialEmoteRegistry.CATEGORY_FOOD -> lang("emote_cat_food")
        SocialEmoteRegistry.CATEGORY_NATURE -> lang("emote_cat_nature")
        SocialEmoteRegistry.CATEGORY_ACTIVITIES -> lang("emote_cat_activities")
        SocialEmoteRegistry.CATEGORY_OBJECTS -> lang("emote_cat_objects")
        SocialEmoteRegistry.CATEGORY_SYMBOLS -> lang("emote_cat_symbols")
        SocialEmoteRegistry.CATEGORY_CUSTOM -> lang("emote_cat_custom")
        else -> SocialEmoteRegistry.humanizeId(category)
    }
}
