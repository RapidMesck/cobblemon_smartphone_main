package com.nbp.cobblemon_smartphone.client.notification

import com.cobblemon.mod.common.client.CobblemonClient
import com.cobblemon.mod.common.client.gui.PartyOverlay
import com.nbp.cobblemon_smartphone.client.RotomDroneClientManager
import com.nbp.cobblemon_smartphone.client.gui.PlayerHeads
import com.nbp.cobblemon_smartphone.client.gui.RotomDialogueOverlay
import com.nbp.cobblemon_smartphone.client.keybind.SmartphoneKeybinds
import com.nbp.cobblemon_smartphone.client.notification.NotificationQueue.Entry
import com.nbp.cobblemon_smartphone.client.social.SocialPhotoClient
import com.nbp.cobblemon_smartphone.client.ui.hd.HdBounds
import com.nbp.cobblemon_smartphone.client.ui.hd.HdCanvas
import com.nbp.cobblemon_smartphone.client.ui.hd.HdColors
import com.nbp.cobblemon_smartphone.client.ui.hd.HdIconAtlas
import com.nbp.cobblemon_smartphone.client.ui.hd.HdTextLayout
import com.nbp.cobblemon_smartphone.client.ui.hd.HdTextLayout.Weight
import com.nbp.cobblemon_smartphone.client.ui.hd.HdUiPreferences
import com.nbp.cobblemon_smartphone.client.ui.hd.HdUiStyle
import com.nbp.cobblemon_smartphone.client.ui.hd.HdViewport
import com.nbp.cobblemon_smartphone.client.ui.hd.NotificationSide
import com.nbp.cobblemon_smartphone.mixin.BossHealthOverlayAccessor
import com.nbp.cobblemon_smartphone.mixin.ToastComponentAccessor
import com.nbp.cobblemon_smartphone.theme.SmartphoneThemeColors
import com.nbp.cobblemon_smartphone.theme.SmartphoneThemeHelper
import com.nbp.cobblemon_smartphone.util.SmartphoneHelper
import net.minecraft.Util
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.sin

/**
 * Draws the cards of the [NotificationCenter] at the top of the screen, over the world and over any menu,
 * with the style and the theme of the player's phone.
 *
 * In the world the two keys answer the cards and are shown on them. In a menu the cursor does it.
 */
object NotificationOverlay {

    /** A card on its way in, in place or on its way out. It outlives the notification to leave the screen. */
    private class View(var entry: Entry, var y: Float) {
        var shown = 0f
        var leaving = false
    }

    private class Hit(val bounds: HdBounds, val entry: Entry, val press: () -> Unit)

    private val views = mutableListOf<View>()
    private var hits = listOf<Hit>()
    private var hovered: Entry? = null
    private var lastFrame = 0L

    /** Over the world. Menus draw the cards themselves, above their own contents. */
    @JvmStatic
    fun renderOnHud(guiGraphics: GuiGraphics) {
        if (Minecraft.getInstance().screen == null && isShown()) render(guiGraphics, cursor = false)
    }

    /**
     * Whether the player can see the cards. They go away with the rest of the HUD and never appear in a photo,
     * but the drone and the camera hide the game's HUD and not these.
     */
    fun isShown(): Boolean {
        val minecraft = Minecraft.getInstance()
        if (minecraft.screen != null) return true
        if (RotomDroneClientManager.isCapturingPhoto() || SocialPhotoClient.isTakingPhoto()) return false
        return !minecraft.options.hideGui || isViewfinderOpen()
    }

    private fun isViewfinderOpen(): Boolean = RotomDroneClientManager.isActive() || SocialPhotoClient.isCameraActive()

    @JvmStatic
    fun renderOnScreen(guiGraphics: GuiGraphics) = render(guiGraphics, cursor = !Minecraft.getInstance().mouseHandler.isMouseGrabbed)

    /** Whether the cursor is on the card of [entry], which then waits. */
    fun isHovered(entry: Entry): Boolean = hovered === entry && Minecraft.getInstance().screen != null

    /** Takes a left click that lands on a card, so it doesn't reach the menu behind. */
    @JvmStatic
    fun handleClick(): Boolean {
        val minecraft = Minecraft.getInstance()
        if (minecraft.player == null || minecraft.screen == null || views.isEmpty()) return false
        val viewport = viewport(minecraft)
        val x = viewport.physMouseToDpX(physicalMouseX(minecraft))
        val y = viewport.physMouseToDpY(physicalMouseY(minecraft))
        val hit = hits.firstOrNull { it.bounds.contains(x, y) } ?: return false
        if (NotificationCenter.visible().any { it === hit.entry }) hit.press()
        return true
    }

    private fun render(guiGraphics: GuiGraphics, cursor: Boolean) {
        val minecraft = Minecraft.getInstance()
        val now = Util.getMillis()
        val elapsed = (now - lastFrame).coerceIn(0L, 100L)
        lastFrame = now

        val player = minecraft.player
        if (player == null) views.clear()
        val visible = if (player == null) emptyList() else NotificationCenter.visible()
        if (visible.isEmpty() && views.isEmpty()) {
            hits = emptyList()
            hovered = null
            return
        }

        val style = HdUiPreferences.getUiStyle()
        HdTextLayout.activeStyle = style
        val viewport = viewport(minecraft)
        val colors = SmartphoneHelper.getSmartphone(player!!)
            ?.let { SmartphoneThemeHelper.resolveCurrentTheme(it).colors } ?: SmartphoneThemeColors.DEFAULT
        val side = HdUiPreferences.getNotificationSide()

        val pose = guiGraphics.pose()
        pose.pushPose()
        // Above the items and tooltips of any menu
        pose.translate(0f, 0f, LAYER)
        val canvas = HdCanvas(viewport, style)
        canvas.begin(guiGraphics)
        val painter = Painter(canvas, colors, now, cursor, minecraft)
        painter.place(visible, side, elapsed)
        canvas.end()
        guiGraphics.flush()
        pose.popPose()

        hits = painter.hits
        hovered = painter.hovered
    }

    /** Same size as on the phone's own screens, but never smaller than the rest of the HUD. */
    private fun viewport(minecraft: Minecraft): HdViewport {
        val window = minecraft.window
        val phone = HdViewport.compute(
            window.width, window.height, window.guiScale, PHONE_WIDTH, PHONE_HEIGHT, HdUiPreferences.getUserScale()
        ).scale
        val scale = maxOf(phone, window.guiScale.toFloat() * HUD_SCALE).coerceAtMost(window.width * MAX_SCREEN_PART / WIDTH)
        return HdViewport(window.width, window.height, window.guiScale, WIDTH, PHONE_HEIGHT, scale, 0f, 0f)
    }

    private fun physicalMouseX(minecraft: Minecraft): Double =
        minecraft.mouseHandler.xpos() * minecraft.window.width / minecraft.window.screenWidth.coerceAtLeast(1)

    private fun physicalMouseY(minecraft: Minecraft): Double =
        minecraft.mouseHandler.ypos() * minecraft.window.height / minecraft.window.screenHeight.coerceAtLeast(1)

    /** GUI pixels already taken at the top of [side] by the game, by a battle or by Rotom. */
    private fun usedHeight(minecraft: Minecraft, side: NotificationSide): Int {
        if (side == NotificationSide.CENTER) {
            if (isViewfinderOpen()) return VIEWFINDER_HEIGHT
            val bars = (minecraft.gui.bossOverlay as BossHealthOverlayAccessor).`cobblemonsmartphone$getEvents`().size
            return if (bars == 0) 0 else (bars * BOSS_BAR_HEIGHT).coerceAtMost(minecraft.window.guiScaledHeight / 3)
        }
        val battle = CobblemonClient.battle?.battleFormat?.battleType
        var used = if (battle == null) 0 else {
            BATTLE_INSET + battle.pokemonPerSide * (if (battle.pokemonPerSide > 1) SMALL_TILE_HEIGHT else TILE_HEIGHT) +
                (battle.actorsPerSide - 1) * BATTLE_INSET
        }
        if (side == NotificationSide.RIGHT) {
            val toasts = (minecraft.toasts as ToastComponentAccessor).`cobblemonsmartphone$getOccupiedSlots`().length()
            val effects = minecraft.player?.activeEffects?.filter { it.showIcon() }.orEmpty()
            val effectRows = if (effects.any { !it.effect.value().isBeneficial }) 2 else if (effects.isNotEmpty()) 1 else 0
            used = maxOf(used, toasts * TOAST_HEIGHT, effectRows * EFFECT_HEIGHT, RotomDialogueOverlay.bottom())
        }
        return used
    }

    /** GUI pixels between the edge of the screen and the cards, for the party that Cobblemon shows on the left. */
    private fun edgeOf(side: NotificationSide): Int {
        val party = side == NotificationSide.LEFT && PartyOverlay.canRender() && CobblemonClient.storage.party.slots.any { it != null }
        return if (party) PARTY_WIDTH else 0
    }

    /** Draws one frame. */
    private class Painter(
        private val canvas: HdCanvas,
        private val colors: SmartphoneThemeColors,
        private val now: Long,
        private val cursor: Boolean,
        private val minecraft: Minecraft
    ) {
        val hits = mutableListOf<Hit>()
        var hovered: Entry? = null

        private val mouseX = canvas.viewport.physMouseToDpX(physicalMouseX(minecraft))
        private val mouseY = canvas.viewport.physMouseToDpY(physicalMouseY(minecraft))
        private val acceptTarget = NotificationCenter.acceptTarget().takeUnless { minecraft.screen != null }
        private val declineTarget = NotificationCenter.declineTarget().takeUnless { minecraft.screen != null }
        private var alpha = 1f

        fun place(visible: List<Entry>, side: NotificationSide, elapsed: Long) {
            val dpPerPixel = canvas.viewport.guiScale.toFloat() / canvas.viewport.scale
            val top = usedHeight(minecraft, side) * dpPerPixel + MARGIN
            val edge = edgeOf(side) * dpPerPixel + MARGIN
            val screenWidth = canvas.viewport.windowWidth / canvas.viewport.scale

            views.forEach { it.leaving = true }
            var y = top
            for (entry in visible) {
                val view = views.firstOrNull { it.entry.card.key == entry.card.key } ?: View(entry, y).also(views::add)
                view.entry = entry
                view.leaving = false
                view.y += (y - view.y) * (1f - exp(-elapsed / GLIDE_MS))
                y += heightOf(entry.card) + SPACING
            }

            // The ones that leave go under the ones that take their place
            for (view in views.sortedBy { !it.leaving }) {
                view.shown = (view.shown + if (view.leaving) -elapsed / LEAVE_MS else elapsed / ENTER_MS).coerceIn(0f, 1f)
                val left = 1f - view.shown
                val eased = 1f - left * left * left
                val card = view.entry.card
                val width = widthOf(card)
                val away = 1f - eased
                val x = when (side) {
                    NotificationSide.LEFT -> edge - (width + edge) * away
                    NotificationSide.CENTER -> (screenWidth - width) * 0.5f
                    NotificationSide.RIGHT -> screenWidth - width - MARGIN + (width + MARGIN) * away
                }
                val slide = if (side == NotificationSide.CENTER) -(heightOf(card) + MARGIN) * away else 0f
                alpha = eased
                draw(view.entry, HdBounds(x, view.y + slide, width, heightOf(card)), active = !view.leaving)
            }
            views.removeAll { it.leaving && it.shown <= 0f }

            val hidden = NotificationCenter.hiddenCount()
            if (hidden > 0) drawHiddenCount(hidden, side, edge, screenWidth, y)
        }

        // --- Size ---

        private fun isCompact(card: NotificationCard) = card.clockFrom != null

        private fun widthOf(card: NotificationCard) = if (isCompact(card)) COMPACT_WIDTH else WIDTH

        private fun heightOf(card: NotificationCard): Float {
            if (isCompact(card)) return COMPACT_HEIGHT
            val text = canvas.lineHeight(TITLE_SIZE, Weight.BOLD) + TITLE_GAP + bodyOf(card).size * canvas.lineHeight(BODY_SIZE)
            val buttons = if (card.accept != null || card.decline != null) BUTTON_GAP + BUTTON_HEIGHT else 0f
            val timer = if (card.countdown) TIMER_SPACE else 0f
            return PADDING * 2 + maxOf(FACE, text) + buttons + timer
        }

        private fun bodyOf(card: NotificationCard): List<HdTextLayout.WrappedLine> {
            val lines = HdTextLayout.wrapSocialText(card.text, TEXT_WIDTH, BODY_SIZE, canvas.viewport.scale)
            // What can't be opened has to be read in full right here
            val most = if (card.onOpen == null) MAX_LINES + 2 else MAX_LINES
            if (lines.size <= most) return lines
            val rest = lines.drop(most - 1).flatMap { it.spans }
            return lines.take(most - 1) +
                HdTextLayout.truncateSocialSpansDp(rest, TEXT_WIDTH, BODY_SIZE, Weight.REGULAR, canvas.viewport.scale)
        }

        // --- Drawing ---

        private fun draw(entry: Entry, box: HdBounds, active: Boolean) {
            val card = entry.card
            val accent = card.kind.accent.resolve(colors)
            val over = cursor && active && box.contains(mouseX, mouseY)
            if (over) hovered = entry

            // A request glows until it is answered
            val pulse = if (card.rank == NotificationRank.REQUEST) 0.5f + 0.5f * sin(now / PULSE_MS) else 0f
            if (pulse > 0f && !canvas.isPixelStyle) {
                canvas.shadow(box.x, box.y, box.width, box.height, RADIUS, blur = 9f, offsetY = 0f, color = fade(accent, 0.55f * pulse))
            }
            canvas.shadow(box.x, box.y, box.width, box.height, RADIUS, blur = 7f, offsetY = 2f, color = fade(0xFF000000.toInt(), 0.4f))
            canvas.gradientRect(
                box.x, box.y, box.width, box.height,
                colorTop = fade(if (over) HdColors.mix(colors.headerNavyLight, colors.primary, 0.2f) else colors.headerNavyLight, 0.97f),
                colorBottom = fade(colors.headerNavy, 0.97f),
                radius = RADIUS,
                borderW = 1f,
                borderColor = fade(HdColors.mix(colors.primaryBorder, accent, if (pulse > 0f) 0.35f + 0.65f * pulse else 0f), 0.85f)
            )

            if (isCompact(card)) drawCompact(entry, box, accent, active) else drawFull(entry, box, accent, active, over)

            // Last, so the buttons are found before the card they are on
            if (active && cursor) {
                hits += Hit(box, entry) {
                    if (card.accept == null && card.onOpen != null) NotificationCenter.activate(entry)
                    else if (card.rank == NotificationRank.PASSING) NotificationCenter.dismiss(card.key)
                }
            }
        }

        private fun drawFull(entry: Entry, box: HdBounds, accent: Int, active: Boolean, over: Boolean) {
            val card = entry.card
            val top = box.y + PADDING
            drawFace(card, box.x + PADDING, top, FACE, accent)

            // Right end of the title: time left, the way to open it or, with a cursor, to put it away
            val right = box.right - PADDING
            val titleHeight = canvas.lineHeight(TITLE_SIZE, Weight.BOLD)
            var used = 0f
            if (card.countdown) {
                val seconds = "${ceil(countdownLeft(entry) / 1000f).toInt()}s"
                used = canvas.measureText(seconds, SMALL_SIZE, Weight.BOLD)
                text(seconds, right - used, top + (titleHeight - canvas.lineHeight(SMALL_SIZE)) * 0.5f, SMALL_SIZE, timerColor(entry, colors.textMuted), Weight.BOLD)
            } else if (over && card.rank == NotificationRank.PASSING) {
                used = CLOSE_SIZE
                val close = HdBounds(right - CLOSE_SIZE, top, CLOSE_SIZE, CLOSE_SIZE)
                val onClose = close.contains(mouseX, mouseY)
                canvas.icon(HdIconAtlas.Icon.CLOSE, close.x + 1.5f, close.y + 1.5f, CLOSE_SIZE - 3f, fade(if (onClose) colors.textPrimary else colors.textMuted))
                hits += Hit(close, entry) { NotificationCenter.dismiss(card.key) }
            } else if (card.onOpen != null && entry === acceptTarget) {
                used = drawHint(SmartphoneKeybinds.NOTIFICATION_ACCEPT, lang("open"), right, top, titleHeight)
            }

            val textX = box.x + PADDING + FACE + FACE_GAP
            val titleSpace = right - textX - (if (used > 0f) used + 5f else 0f)
            val counter = if (card.count > 1) "+${card.count - 1}" else ""
            val counterWidth = if (counter.isEmpty()) 0f else canvas.measureText(counter, SMALL_SIZE, Weight.BOLD) + 7f
            val title = canvas.truncate(card.title, titleSpace - counterWidth, TITLE_SIZE, Weight.BOLD)
            val titleWidth = text(title, textX, top, TITLE_SIZE, colors.textPrimary, Weight.BOLD)
            if (counter.isNotEmpty()) {
                val pillHeight = canvas.lineHeight(SMALL_SIZE) + 1f
                val pillY = top + (titleHeight - pillHeight) * 0.5f
                canvas.rect(textX + titleWidth + 3f, pillY, counterWidth - 1f, pillHeight, fade(accent, 0.9f), pillHeight * 0.5f)
                text(counter, textX + titleWidth + 6f, pillY + 0.5f, SMALL_SIZE, 0xFFFFFFFF.toInt(), Weight.BOLD)
            }

            var y = top + titleHeight + TITLE_GAP
            for (line in bodyOf(card)) {
                canvas.socialLine(line, textX, y, BODY_SIZE, fade(colors.textSecondary, 0.92f), fade(colors.primaryHover), fade(colors.gold))
                y += canvas.lineHeight(BODY_SIZE)
            }
            y = maxOf(y, top + FACE)

            val buttons = listOfNotNull(card.accept, card.decline)
            if (buttons.isNotEmpty()) {
                y += BUTTON_GAP
                // The key names have very different lengths, so what is left is shared and not the whole width
                val content = buttons.map { contentWidth(entry, it, accepts = it === card.accept, icon = true) }
                val spare = (box.width - PADDING * 2 - BUTTON_SPACING * (buttons.size - 1) - content.sum()) / buttons.size
                var x = box.x + PADDING
                buttons.forEachIndexed { index, button ->
                    val width = content[index] + spare
                    drawButton(entry, button, HdBounds(x, y, width, BUTTON_HEIGHT), accepts = button === card.accept, active = active)
                    x += width + BUTTON_SPACING
                }
            }
            if (card.countdown) drawTimer(entry, box, accent)
        }

        /** A running call: small, because it stays for as long as the call. */
        private fun drawCompact(entry: Entry, box: HdBounds, accent: Int, active: Boolean) {
            val card = entry.card
            val face = COMPACT_HEIGHT - 9f
            drawFace(card, box.x + 5f, box.y + 4.5f, face, accent, badge = false)

            val button = card.decline
            val buttonWidth = if (button == null) 0f else COMPACT_BUTTON_WIDTH + keyWidth(entry, accepts = false)
            val clock = PhoneNotifications.clock(System.currentTimeMillis() - (card.clockFrom ?: 0L))
            val clockWidth = canvas.measureText(clock, BODY_SIZE, Weight.BOLD)
            val textX = box.x + face + 10f
            val space = box.right - 5f - buttonWidth - 5f - clockWidth - 5f - textX
            val title = canvas.truncate(card.title, space, BODY_SIZE, Weight.BOLD)
            val textY = box.y + (box.height - canvas.lineHeight(BODY_SIZE, Weight.BOLD)) * 0.5f
            text(title, textX, textY, BODY_SIZE, colors.textPrimary, Weight.BOLD)
            text(clock, box.right - 10f - buttonWidth - clockWidth, textY, BODY_SIZE, HdColors.mix(accent, 0xFFFFFFFF.toInt(), 0.35f), Weight.BOLD)
            if (button != null) {
                val bounds = HdBounds(box.right - 5f - buttonWidth, box.y + 5f, buttonWidth, box.height - 10f)
                drawButton(entry, button, bounds, accepts = false, active = active, compact = true)
            }
        }

        private fun drawFace(card: NotificationCard, x: Float, y: Float, size: Float, accent: Int, badge: Boolean = true) {
            val sender = card.sender
            if (sender == null) {
                canvas.rect(x, y, size, size, fade(accent, 0.25f), size * 0.5f, 1f, fade(accent, 0.8f))
                val icon = size * 0.52f
                canvas.icon(card.kind.icon, x + (size - icon) * 0.5f, y + (size - icon) * 0.5f, icon, fade(HdColors.mix(accent, 0xFFFFFFFF.toInt(), 0.45f)))
                return
            }
            canvas.playerAvatar(
                PlayerHeads.skinFor(sender.uuid, sender.name, sender.skinUrl), x, y, size,
                borderW = 1f,
                borderColor = fade(if (badge) colors.primaryBorder else accent),
                tint = fade(0xFFFFFFFF.toInt())
            )
            if (!badge) return
            val badgeSize = 12.5f
            val bx = x + size - badgeSize + 3f
            val by = y + size - badgeSize + 3f
            canvas.rect(bx, by, badgeSize, badgeSize, fade(accent), badgeSize * 0.5f, 1.2f, fade(colors.headerNavy))
            canvas.icon(card.kind.icon, bx + 2.75f, by + 2.75f, badgeSize - 5.5f, fade(0xFFFFFFFF.toInt()))
        }

        private fun contentWidth(entry: Entry, button: NotificationButton, accepts: Boolean, icon: Boolean): Float =
            keyWidth(entry, accepts) + (if (icon) ICON_SIZE + 3f else 0f) + canvas.measureText(button.label, BODY_SIZE, Weight.BOLD)

        private fun colorOf(entry: Entry, button: NotificationButton, accepts: Boolean): Int = when {
            accepts -> colors.success
            // Taking back what the player asked for harms nobody, so it doesn't call for attention
            entry.card.rank == NotificationRank.ONGOING && !button.hold -> HdColors.mix(colors.headerNavyLight, 0xFFFFFFFF.toInt(), 0.18f)
            else -> HdColors.mix(colors.danger, colors.headerNavy, 0.18f)
        }

        private fun drawButton(entry: Entry, button: NotificationButton, box: HdBounds, accepts: Boolean, active: Boolean, compact: Boolean = false) {
            val over = cursor && active && box.contains(mouseX, mouseY)
            val base = HdColors.mix(colorOf(entry, button, accepts), if (over) 0xFFFFFFFF.toInt() else colors.headerNavy, if (over) 0.12f else 0.2f)
            val radius = if (compact) box.height * 0.5f else BUTTON_RADIUS
            canvas.rect(box.x, box.y, box.width, box.height, fade(base), radius, 0.8f, fade(HdColors.mix(base, 0xFFFFFFFF.toInt(), 0.3f)))
            val held = if (button.hold) NotificationCenter.holdProgress(entry) else 0f
            if (held > 0f) {
                canvas.clipped(box.x, box.y, box.width * held, box.height) {
                    canvas.rect(box.x, box.y, box.width, box.height, fade(0xFFFFFFFF.toInt(), 0.35f), radius)
                }
            }

            val key = keyWidth(entry, accepts)
            // The label matters more than the icon when there is no room for both
            val iconSpace = if (compact) ICON_SIZE else if (contentWidth(entry, button, accepts, icon = true) <= box.width - 6f) ICON_SIZE + 3f else 0f
            val label = if (compact) "" else canvas.truncate(button.label, box.width - key - iconSpace - 6f, BODY_SIZE, Weight.BOLD)
            val labelWidth = if (label.isEmpty()) 0f else canvas.measureText(label, BODY_SIZE, Weight.BOLD)
            var x = box.x + (box.width - key - iconSpace - labelWidth) * 0.5f
            if (key > 0f) {
                drawKey(if (accepts) SmartphoneKeybinds.NOTIFICATION_ACCEPT else SmartphoneKeybinds.NOTIFICATION_DECLINE, x, box.y + box.height * 0.5f)
                x += key
            }
            if (iconSpace > 0f) {
                canvas.icon(button.icon, x, box.y + (box.height - ICON_SIZE) * 0.5f, ICON_SIZE, fade(0xFFFFFFFF.toInt()))
            }
            if (label.isNotEmpty()) {
                text(label, x + iconSpace, box.y + (box.height - canvas.lineHeight(BODY_SIZE, Weight.BOLD)) * 0.5f, BODY_SIZE, 0xFFFFFFFF.toInt(), Weight.BOLD)
            }
            if (active && cursor) hits += Hit(box, entry) { NotificationCenter.press(button) }
        }

        // --- Keys ---

        /** Room for the key of a button, or 0 while it isn't the one the key presses. */
        private fun keyWidth(entry: Entry, accepts: Boolean): Float {
            if (entry !== (if (accepts) acceptTarget else declineTarget)) return 0f
            val key = if (accepts) SmartphoneKeybinds.NOTIFICATION_ACCEPT else SmartphoneKeybinds.NOTIFICATION_DECLINE
            return canvas.measureText(nameOf(key), KEY_SIZE, Weight.BOLD) + KEY_PADDING * 2 + 4f
        }

        private fun drawKey(key: KeyMapping, x: Float, centerY: Float): Float {
            val name = nameOf(key)
            val width = canvas.measureText(name, KEY_SIZE, Weight.BOLD) + KEY_PADDING * 2
            val height = canvas.lineHeight(KEY_SIZE, Weight.BOLD) + 2f
            canvas.rect(x, centerY - height * 0.5f, width, height, fade(0xFF000000.toInt(), 0.45f), 3f, 0.7f, fade(0xFFFFFFFF.toInt(), 0.45f))
            text(name, x + KEY_PADDING, centerY - height * 0.5f + 1f, KEY_SIZE, 0xFFFFFFFF.toInt(), Weight.BOLD)
            return width
        }

        private fun drawHint(key: KeyMapping, label: String, right: Float, top: Float, height: Float): Float {
            val labelWidth = canvas.measureText(label, SMALL_SIZE)
            val keyWidth = canvas.measureText(nameOf(key), KEY_SIZE, Weight.BOLD) + KEY_PADDING * 2
            text(label, right - labelWidth, top + (height - canvas.lineHeight(SMALL_SIZE)) * 0.5f, SMALL_SIZE, colors.textMuted)
            drawKey(key, right - labelWidth - 3f - keyWidth, top + height * 0.5f)
            return labelWidth + 3f + keyWidth
        }

        private fun nameOf(key: KeyMapping): String =
            if (key.isUnbound) Component.translatable("cobblemon_smartphone.social.key_unbound").string else key.translatedKeyMessage.string

        // --- Time ---

        private fun countdownLeft(entry: Entry): Long =
            ((entry.leftMs ?: 0L) - PhoneNotifications.INVITE_GRACE_MS).coerceAtLeast(0L)

        private fun timerColor(entry: Entry, calm: Int): Int = if (countdownLeft(entry) < HURRY_MS) HdColors.mix(colors.danger, 0xFFFFFFFF.toInt(), 0.4f) else calm

        private fun drawTimer(entry: Entry, box: HdBounds, accent: Int) {
            val total = ((entry.card.lifetimeMs ?: return) - PhoneNotifications.INVITE_GRACE_MS).coerceAtLeast(1L)
            val width = box.width - PADDING * 2
            val y = box.bottom - TIMER_SPACE - 0.5f
            canvas.rect(box.x + PADDING, y, width, 2.2f, fade(0xFFFFFFFF.toInt(), 0.14f), 1.1f)
            canvas.rect(box.x + PADDING, y, width * countdownLeft(entry) / total, 2.2f, fade(timerColor(entry, accent)), 1.1f)
        }

        private fun drawHiddenCount(hidden: Int, side: NotificationSide, edge: Float, screenWidth: Float, y: Float) {
            val label = Component.translatable("cobblemon_smartphone.notification.more", hidden).string
            val width = canvas.measureText(label, SMALL_SIZE, Weight.BOLD) + 14f
            val x = when (side) {
                NotificationSide.LEFT -> edge
                NotificationSide.CENTER -> (screenWidth - width) * 0.5f
                NotificationSide.RIGHT -> screenWidth - MARGIN - width
            }
            val height = canvas.lineHeight(SMALL_SIZE) + 5f
            alpha = 1f
            canvas.rect(x, y, width, height, fade(colors.headerNavy, 0.9f), height * 0.5f, 0.8f, fade(colors.primaryBorder, 0.6f))
            text(label, x + 7f, y + 2.5f, SMALL_SIZE, colors.textSecondary, Weight.BOLD)
        }

        private fun text(text: String, x: Float, y: Float, size: Float, color: Int, weight: Weight = Weight.REGULAR): Float =
            canvas.text(text, x, y, size, fade(color), weight)

        private fun fade(color: Int, factor: Float = 1f): Int = HdColors.multiplyAlpha(color, factor * alpha)

        private fun lang(key: String): String = Component.translatable("cobblemon_smartphone.notification.$key").string
    }

    // Sizes in the phone's own units
    private const val PHONE_WIDTH = 422f
    private const val PHONE_HEIGHT = 414f
    private const val WIDTH = 212f
    private const val COMPACT_WIDTH = 168f
    private const val COMPACT_HEIGHT = 26f
    private const val COMPACT_BUTTON_WIDTH = 26f
    private const val MARGIN = 7f
    private const val SPACING = 5f
    private const val PADDING = 8f
    private const val RADIUS = 11f
    private const val FACE = 26f
    private const val FACE_GAP = 9f
    private const val TEXT_WIDTH = WIDTH - PADDING * 2 - FACE - FACE_GAP
    private const val TITLE_SIZE = 9.8f
    private const val TITLE_GAP = 1.5f
    private const val BODY_SIZE = 8.7f
    private const val SMALL_SIZE = 7.6f
    private const val KEY_SIZE = 7f
    private const val KEY_PADDING = 3.5f
    private const val MAX_LINES = 2
    private const val CLOSE_SIZE = 11f
    private const val BUTTON_GAP = 7f
    private const val BUTTON_HEIGHT = 18f
    private const val BUTTON_SPACING = 6f
    private const val BUTTON_RADIUS = 7f
    private const val ICON_SIZE = 8f
    private const val TIMER_SPACE = 6f

    private const val HUD_SCALE = 0.6f
    private const val MAX_SCREEN_PART = 0.45f
    private const val LAYER = 600f

    // Milliseconds
    private const val ENTER_MS = 280f
    private const val LEAVE_MS = 200f
    private const val GLIDE_MS = 80f
    private const val PULSE_MS = 280f
    private const val HURRY_MS = 8_000L

    // What the game and Cobblemon draw at the top of the screen, in GUI pixels
    private const val BOSS_BAR_HEIGHT = 19
    private const val VIEWFINDER_HEIGHT = 27
    private const val TOAST_HEIGHT = 32
    private const val EFFECT_HEIGHT = 27
    private const val PARTY_WIDTH = 68
    private const val BATTLE_INSET = 10
    private const val TILE_HEIGHT = 40
    private const val SMALL_TILE_HEIGHT = 30
}
