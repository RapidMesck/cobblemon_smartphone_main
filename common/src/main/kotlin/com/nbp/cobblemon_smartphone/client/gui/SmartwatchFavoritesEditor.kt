package com.nbp.cobblemon_smartphone.client.gui

import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.api.SmartphoneAction
import com.nbp.cobblemon_smartphone.api.SmartphoneActionRegistry
import com.nbp.cobblemon_smartphone.client.keybind.SmartphoneKeybinds
import com.nbp.cobblemon_smartphone.client.smartwatch.FavoriteSlots
import com.nbp.cobblemon_smartphone.client.smartwatch.HologramPainter
import com.nbp.cobblemon_smartphone.client.smartwatch.HologramWheel
import com.nbp.cobblemon_smartphone.client.smartwatch.WheelHighlight
import com.nbp.cobblemon_smartphone.client.smartwatch.WheelPages
import com.nbp.cobblemon_smartphone.client.ui.hd.AppIconNode
import com.nbp.cobblemon_smartphone.client.ui.hd.ButtonNode
import com.nbp.cobblemon_smartphone.client.ui.hd.HdAlign
import com.nbp.cobblemon_smartphone.client.ui.hd.HdBackground
import com.nbp.cobblemon_smartphone.client.ui.hd.HdBounds
import com.nbp.cobblemon_smartphone.client.ui.hd.HdBuilder
import com.nbp.cobblemon_smartphone.client.ui.hd.HdColorSpec
import com.nbp.cobblemon_smartphone.client.ui.hd.HdIconAtlas
import com.nbp.cobblemon_smartphone.client.ui.hd.HdMeasureContext
import com.nbp.cobblemon_smartphone.client.ui.hd.HdNode
import com.nbp.cobblemon_smartphone.client.ui.hd.HdPadding
import com.nbp.cobblemon_smartphone.client.ui.hd.HdRenderContext
import com.nbp.cobblemon_smartphone.client.ui.hd.HdSizeSpec
import com.nbp.cobblemon_smartphone.client.ui.hd.HdStateStore
import com.nbp.cobblemon_smartphone.client.ui.hd.HdTextLayout
import com.nbp.cobblemon_smartphone.theme.SmartphoneAppIconRenderer.mixRgb
import com.nbp.cobblemon_smartphone.theme.SmartphoneTheme
import net.minecraft.Util
import net.minecraft.network.chat.Component
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The smartwatch tab of the settings: the app wheel beside the player's apps.
 *
 * Clicking an app puts it on the lit slot. Apps can also be dragged to the wheel, between its slots, or
 * off it to be removed. It keeps the state between frames, since the screen rebuilds its nodes on each one.
 */
class SmartwatchFavoritesEditor(
    private val slots: FavoriteSlots,
    private var selected: Int?,
    private val playClick: () -> Unit,
    private val showMessage: (String) -> Unit
) {
    private class Drag(val app: String, val fromWheel: Boolean, val startX: Float, val startY: Float) {
        var moved = false
    }

    private val highlight = WheelHighlight()
    private var openedAt = 0L
    private var wheelBounds = HdBounds.EMPTY
    private var drag: Drag? = null
    private var hoveredApp: String? = null

    /** Favorites before they were cleared, to undo it. */
    private var cleared: Map<Int, String>? = null

    /** Plays the wheel animation again and lights the first free slot, unless one is already chosen. */
    fun open() {
        openedAt = Util.getMillis()
        drag = null
        selected = selected ?: slots.nextFree()
    }

    /**
     * @param apps enabled apps, in home screen order
     * @param visibleApps ids of the ones shown on the home screen, used to fill the wheel
     */
    fun build(builder: HdBuilder, theme: SmartphoneTheme, apps: List<SmartphoneAction>, visibleApps: List<String>) {
        if (openedAt == 0L) open()
        builder.stack(
            padding = HdPadding.symmetric(horizontal = 7f, vertical = 5f),
            width = HdSizeSpec.Fill,
            height = HdSizeSpec.Weight(1f)
        ) { layers ->
            layers.row(gap = 6f, crossAlign = HdAlign.STRETCH, width = HdSizeSpec.Fill, height = HdSizeSpec.Fill) { row ->
                buildWheel(row, theme, visibleApps)
                buildApps(row, theme, apps)
            }
            layers.add(DraggedAppNode(theme)) {
                width = HdSizeSpec.Fill
                height = HdSizeSpec.Fill
            }
        }
    }

    private fun buildWheel(row: HdBuilder, theme: SmartphoneTheme, visibleApps: List<String>) {
        row.column(
            gap = 4f,
            crossAlign = HdAlign.CENTER,
            mainAlign = HdAlign.CENTER,
            padding = HdPadding.symmetric(horizontal = 6f, vertical = 5f),
            height = HdSizeSpec.Fill,
            background = stage(theme)
        ) { column ->
            column.add(WheelNode(theme))
            column.text(
                text = tr("hint"),
                size = 7.6f,
                color = HdColorSpec.Token("text_secondary"),
                wrap = true,
                align = HdAlign.CENTER
            ) { width = HdSizeSpec.Fixed(WHEEL_SIZE) }
            column.row(gap = 6f, mainAlign = HdAlign.CENTER, width = HdSizeSpec.Fixed(WHEEL_SIZE)) { buttons ->
                buttons.smallButton(tr("fill"), HdIconAtlas.Icon.SPARKLES, enabled = slots.nextFree() != null) {
                    slots.fill(visibleApps)
                    changed()
                }
                val undo = cleared
                if (undo != null) {
                    buttons.smallButton(tr("undo"), HdIconAtlas.Icon.REFRESH) {
                        slots.restore(undo)
                        changed()
                    }
                } else {
                    buttons.smallButton(tr("clear"), HdIconAtlas.Icon.TRASH, enabled = slots.count > 0) {
                        val before = slots.snapshot()
                        slots.restore(emptyMap())
                        changed()
                        cleared = before
                        selected = 0
                    }
                }
            }
        }
    }

    private fun HdBuilder.smallButton(label: String, icon: HdIconAtlas.Icon, enabled: Boolean = true, onClick: () -> Unit) {
        button(label, icon, ButtonNode.Variant.SURFACE, fontSize = 8f, radius = 7f, enabled = enabled, onClick = {
            if (enabled) {
                playClick()
                onClick()
            }
        }) {
            iconSizeDp = 10f
            padding = HdPadding.symmetric(horizontal = 8f, vertical = 4f)
        }
    }

    private fun buildApps(row: HdBuilder, theme: SmartphoneTheme, apps: List<SmartphoneAction>) {
        row.column(
            width = HdSizeSpec.Weight(1f),
            height = HdSizeSpec.Fill,
            padding = HdPadding.all(6f),
            background = HdBackground(
                color = HdColorSpec.Token("surface"),
                radius = 10f,
                borderWidth = 0.8f,
                borderColor = HdColorSpec.Token("primary_border")
            )
        ) { column ->
            column.scroll("smartwatch_favorites_apps") { list ->
                list.grid(columns = 3, colGap = 4f, rowGap = 4f) { grid ->
                    for (app in apps) grid.add(AppNode(theme, app))
                }
            }
        }
    }

    /** Dark backdrop, for the hologram to glow as in the world. */
    private fun stage(theme: SmartphoneTheme): HdBackground {
        val top = mixRgb(theme.colors.headerNavy, 0x000000, 0.35f)
        val bottom = mixRgb(theme.colors.headerNavy, 0x000000, 0.7f)
        return HdBackground(
            color = HdColorSpec.Fixed(OPAQUE or top),
            colorBottom = HdColorSpec.Fixed(OPAQUE or bottom),
            radius = 10f,
            borderWidth = 0.8f,
            borderColor = HdColorSpec.Token("primary_border")
        )
    }

    // --- Changes ---

    private fun changed() {
        cleared = null
        selected = slots.nextFree(selected ?: 0) ?: selected
    }

    private fun put(slot: Int, app: String) {
        val wasFree = slots[slot] == null
        slots.put(slot, app)
        cleared = null
        // Filling the wheel moves on to the next free slot; replacing an app stays on it
        selected = if (wasFree) slots.nextFree(slot) ?: slot else slot
    }

    private fun remove(slot: Int) {
        slots.remove(slot)
        cleared = null
        selected = slot
    }

    private fun clickApp(app: String) {
        val current = slots.slotOf(app)
        val target = selected ?: slots.nextFree()
        when {
            current != null -> selected = current
            target != null -> put(target, app)
            else -> showMessage(tr("choose_slot"))
        }
    }

    // --- Mouse ---

    private fun press(app: String?, fromWheel: Boolean, x: Float, y: Float) {
        drag = app?.let { Drag(it, fromWheel, x, y) }
    }

    private fun move(x: Float, y: Float) {
        val drag = drag ?: return
        if (abs(x - drag.startX) + abs(y - drag.startY) > DRAG_DISTANCE) drag.moved = true
    }

    private fun release(x: Float, y: Float) {
        val dropped = drag ?: return
        drag = null
        val target = sectorAt(x, y)
        when {
            !dropped.moved -> if (!dropped.fromWheel) clickApp(dropped.app) else return
            target != null -> if (slots[target] == dropped.app) return else dropOn(target, dropped.app)
            dropped.fromWheel && isOffWheel(x, y) -> slots.slotOf(dropped.app)?.let(::remove)
            else -> return
        }
        playClick()
    }

    private fun dropOn(slot: Int, app: String) {
        slots.put(slot, app)
        cleared = null
        selected = slot
    }

    private val unit: Float get() = wheelBounds.width / WHEEL_UNITS

    private fun distance(x: Float, y: Float): Float = hypot(x - wheelBounds.centerX, y - wheelBounds.centerY) / unit

    private fun sectorAt(x: Float, y: Float): Int? {
        if (wheelBounds.width <= 0f || distance(x, y) !in HologramWheel.INNER..REACH) return null
        return WheelPages.sectorAt(x - wheelBounds.centerX, y - wheelBounds.centerY)
    }

    private fun isOffWheel(x: Float, y: Float): Boolean = wheelBounds.width > 0f && distance(x, y) > REACH

    // --- Nodes ---

    private inner class WheelNode(private val theme: SmartphoneTheme) : HdNode() {
        override fun measureContent(ctx: HdMeasureContext, availContentW: Float, availContentH: Float) = WHEEL_SIZE to WHEEL_SIZE

        override fun arrange(x: Float, y: Float, w: Float, h: Float) {
            super.arrange(x, y, w, h)
            wheelBounds = bounds
        }

        override fun renderContent(rc: HdRenderContext) {
            val now = Util.getMillis()
            val dragged = drag?.takeIf { it.moved }
            val pointed = sectorAt(rc.mouseDpX, rc.mouseDpY)
            val aimed = when {
                dragged != null -> pointed
                else -> pointed ?: hoveredApp?.let(slots::slotOf) ?: selected
            }
            hoveredApp = null // The apps are drawn after the wheel and set it again
            highlight.update(aimed)

            val strength = ((now - openedAt) / REVEAL_MILLIS).coerceIn(0f, 1f)
            val viewport = rc.canvas.viewport
            val scale = viewport.toMcGuiScale(unit)
            val pose = rc.guiGraphics.pose()
            rc.canvas.flush()
            pose.pushPose()
            pose.translate(viewport.toMcGuiX(bounds.centerX), viewport.toMcGuiY(bounds.centerY), 0f)
            pose.scale(scale, scale, 1f)
            HologramPainter.wheel(pose, HologramPainter.palette(theme), highlight, strength, now / 1000f)
            for (slot in 0 until WheelPages.SECTORS) {
                val lit = highlight[slot]
                val alpha = HologramWheel.reveal(slot, strength)
                val app = slots[slot]?.let(SmartphoneActionRegistry::getActionById)
                HologramPainter.atSector(pose, slot, lit) {
                    if (app == null) {
                        HologramPainter.emptySlot(pose, theme, lit, alpha)
                    } else {
                        val visibility = if (dragged?.app == app.id || !app.isEnabled()) 0.3f else 1f
                        HologramPainter.app(pose, theme, app, lit, alpha * visibility)
                    }
                }
            }
            pose.popPose()
            drawLabel(rc, dragged, aimed)
        }

        private fun drawLabel(rc: HdRenderContext, dragged: Drag?, aimed: Int?) {
            val leaving = dragged != null && dragged.fromWheel && isOffWheel(rc.mouseDpX, rc.mouseDpY)
            val app = (dragged?.app ?: aimed?.let { slots[it] })?.let(SmartphoneActionRegistry::getActionById)
            val (title, detail) = when {
                leaving -> tr("remove") to null
                app != null -> app.displayName.string to aimed?.takeIf { dragged == null }?.let(::hotkey)
                aimed != null || dragged != null -> tr("choose_app") to null
                else -> tr("count", slots.count, WheelPages.SECTORS) to null
            }
            val color = if (leaving) HologramPainter.alert(theme) else 0xFFFFFF
            val width = LABEL_WIDTH * unit
            // Slightly smaller letters rather than a cut word; the pixel font may only have tiny ones to offer
            val smallest = rc.canvas.lineHeight(LABEL_SIZES.first(), HdTextLayout.Weight.BOLD) * LEGIBLE
            val size = LABEL_SIZES.firstOrNull { size ->
                rc.canvas.lineHeight(size, HdTextLayout.Weight.BOLD) >= smallest &&
                    title.split(' ').all { rc.canvas.measureText(it, size, HdTextLayout.Weight.BOLD) <= width }
            } ?: LABEL_SIZES.first()
            val lines = wrap(rc, title, width, size, maxLines = if (detail == null) 3 else 2)
            // A small window has no room for some names: the pointer shows them whole
            val pointing = dragged == null && sectorAt(rc.mouseDpX, rc.mouseDpY) != null
            tooltip = title.takeIf { pointing && lines.joinToString(" ") != title }
            val lineHeight = rc.canvas.lineHeight(size, HdTextLayout.Weight.BOLD)
            val detailHeight = if (detail == null) 0f else rc.canvas.lineHeight(DETAIL_SIZE) + 1.5f
            var y = bounds.centerY - (lines.size * lineHeight + detailHeight) / 2f
            for (line in lines) {
                rc.canvas.textCentered(line, bounds.centerX, y, size, OPAQUE or color, HdTextLayout.Weight.BOLD)
                y += lineHeight
            }
            if (detail != null) {
                val text = rc.canvas.truncate(detail, width, DETAIL_SIZE)
                rc.canvas.textCentered(text, bounds.centerX, y + 1.5f, DETAIL_SIZE, OPAQUE or HologramPainter.glow(theme))
            }
        }

        /** Breaks [text] between words only, shortening the ones that are wider than the label. */
        private fun wrap(rc: HdRenderContext, text: String, width: Float, size: Float, maxLines: Int): List<String> {
            val weight = HdTextLayout.Weight.BOLD
            val lines = mutableListOf<String>()
            for (word in text.split(' ')) {
                val joined = lines.lastOrNull()?.let { "$it $word" }
                if (joined != null && (lines.size == maxLines || rc.canvas.measureText(joined, size, weight) <= width)) {
                    lines[lines.lastIndex] = joined
                } else {
                    lines += rc.canvas.truncate(word, width, size, weight)
                }
            }
            return lines.map { rc.canvas.truncate(it, width, size, weight) }
        }

        /** The favorites also answer to the quick action keys. */
        private fun hotkey(slot: Int): String? {
            val key = SmartphoneKeybinds.QUICK_ACTION_SLOTS[slot]
            if (key.isUnbound || !CobblemonSmartphone.config.features.enableQuickActions) return null
            return tr("hotkey", key.translatedKeyMessage.string)
        }

        override fun onMouseDown(dpX: Float, dpY: Float, button: Int, state: HdStateStore): Boolean {
            val slot = sectorAt(dpX, dpY) ?: return false
            when (button) {
                0 -> {
                    selected = slot
                    press(slots[slot], fromWheel = true, dpX, dpY)
                }
                1 -> if (slots[slot] != null) remove(slot) else return false
                else -> return false
            }
            playClick()
            return true
        }

        override fun onMouseDrag(dpX: Float, dpY: Float, state: HdStateStore): Boolean = true.also { move(dpX, dpY) }

        override fun onMouseUp(dpX: Float, dpY: Float, button: Int, state: HdStateStore): Boolean = true.also { release(dpX, dpY) }
    }

    /** An app to pick, marked when it is already on the wheel. */
    private inner class AppNode(private val theme: SmartphoneTheme, private val app: SmartphoneAction) : HdNode() {
        init {
            id = "smartwatch_app_${app.id}"
            tooltip = app.displayName.string.takeIf { drag == null }
            background = HdBackground(color = HdColorSpec.TRANSPARENT, radius = 8f)
            hoverBackground = HdBackground(color = HdColorSpec.Token("primary", 0.22f), radius = 8f)
        }

        override fun measureContent(ctx: HdMeasureContext, availContentW: Float, availContentH: Float) = availContentW to APP_SIZE + 4f

        override fun renderContent(rc: HdRenderContext) {
            if (isHovered(rc)) hoveredApp = app.id
            val onWheel = slots.slotOf(app.id) != null
            val x = bounds.centerX - APP_SIZE / 2f
            val y = bounds.centerY - APP_SIZE / 2f
            drawAppIcon(rc, theme, app, x, y, if (onWheel) 0.5f else 1f)
            if (onWheel) {
                val radius = 5.5f
                val centerX = x + APP_SIZE - 3f
                val centerY = y + 3f
                rc.canvas.circle(centerX, centerY, radius, rc.colors.gold)
                rc.canvas.icon(HdIconAtlas.Icon.CHECK, centerX - 4f, centerY - 4f, 8f, 0xFF1B1917.toInt())
            }
        }

        override fun onMouseDown(dpX: Float, dpY: Float, button: Int, state: HdStateStore): Boolean {
            if (button != 0) return false
            press(app.id, fromWheel = false, dpX, dpY)
            return true
        }

        override fun onMouseDrag(dpX: Float, dpY: Float, state: HdStateStore): Boolean = true.also { move(dpX, dpY) }

        override fun onMouseUp(dpX: Float, dpY: Float, button: Int, state: HdStateStore): Boolean = true.also { release(dpX, dpY) }
    }

    /** The app under the pointer while it is dragged, over everything else. */
    private inner class DraggedAppNode(private val theme: SmartphoneTheme) : HdNode() {
        override fun measureContent(ctx: HdMeasureContext, availContentW: Float, availContentH: Float) = availContentW to availContentH

        override fun hitTest(dpX: Float, dpY: Float, outPath: MutableList<HdNode>) = Unit

        override fun renderContent(rc: HdRenderContext) {
            val drag = drag?.takeIf { it.moved } ?: return
            val app = SmartphoneActionRegistry.getActionById(drag.app) ?: return
            val x = rc.mouseDpX - APP_SIZE / 2f
            val y = rc.mouseDpY - APP_SIZE / 2f
            drawAppIcon(rc, theme, app, x, y, 0.9f)
            if (drag.fromWheel && isOffWheel(rc.mouseDpX, rc.mouseDpY)) {
                rc.canvas.circle(x + APP_SIZE - 3f, y + 3f, 6.5f, rc.colors.danger)
                rc.canvas.icon(HdIconAtlas.Icon.TRASH, x + APP_SIZE - 7.5f, y - 1.5f, 9f, 0xFFFFFFFF.toInt())
            }
        }
    }

    private fun drawAppIcon(rc: HdRenderContext, theme: SmartphoneTheme, app: SmartphoneAction, x: Float, y: Float, alpha: Float) {
        val icon = AppIconNode(theme, app.id, app.texture, APP_SIZE, alpha, app.glyph)
        icon.arrange(x, y, APP_SIZE, APP_SIZE)
        icon.render(rc)
    }

    private fun tr(key: String, vararg args: Any): String =
        Component.translatable("cobblemon_smartphone.smartwatch.favorites.$key", *args).string

    private companion object {
        const val OPAQUE = 0xFF shl 24

        // Sizes in dp
        const val WHEEL_SIZE = 176f
        const val APP_SIZE = 32f
        val LABEL_SIZES = listOf(8.4f, 7.6f, 6.8f)
        const val LEGIBLE = 0.6f
        const val DETAIL_SIZE = 8f
        const val DRAG_DISTANCE = 4f

        // Wheel units
        const val WHEEL_UNITS = 198f
        const val LABEL_WIDTH = 67f
        /** An app can be dropped a little past the rim. */
        const val REACH = 100f

        const val REVEAL_MILLIS = 420f
    }
}
