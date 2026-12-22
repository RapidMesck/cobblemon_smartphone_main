package com.nbp.cobblemon_smartphone.client.gui

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.api.moves.MoveTemplate
import com.cobblemon.mod.common.api.moves.Moves
import com.cobblemon.mod.common.client.CobblemonClient
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState
import com.cobblemon.mod.common.item.components.TMMoveComponent
import com.cobblemon.mod.common.pokemon.Pokemon
import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.actions.TmMachineAction
import com.nbp.cobblemon_smartphone.client.TmCloudClientState
import com.nbp.cobblemon_smartphone.client.ui.hd.ButtonNode
import com.nbp.cobblemon_smartphone.client.ui.hd.HdAlign
import com.nbp.cobblemon_smartphone.client.ui.hd.HdBackground
import com.nbp.cobblemon_smartphone.client.ui.hd.HdBuilder
import com.nbp.cobblemon_smartphone.client.ui.hd.HdColorSpec
import com.nbp.cobblemon_smartphone.client.ui.hd.HdIconAtlas
import com.nbp.cobblemon_smartphone.client.ui.hd.HdPadding
import com.nbp.cobblemon_smartphone.client.ui.hd.HdPhoneScreen
import com.nbp.cobblemon_smartphone.client.ui.hd.HdSizeSpec
import com.nbp.cobblemon_smartphone.client.ui.hd.HdStateStore
import com.nbp.cobblemon_smartphone.client.ui.hd.HdTextLayout
import com.nbp.cobblemon_smartphone.item.SmartphoneColor
import com.nbp.cobblemon_smartphone.network.packet.OpenTmMachinePacket
import com.nbp.cobblemon_smartphone.network.packet.RequestTmCloudSyncPacket
import com.nbp.cobblemon_smartphone.network.packet.TmCloudDepositPacket
import com.nbp.cobblemon_smartphone.network.packet.TmCloudTeachPacket
import com.nbp.cobblemon_smartphone.network.packet.TmCloudTeachResultPacket
import com.nbp.cobblemon_smartphone.network.packet.TmCloudWithdrawPacket
import com.nbp.cobblemon_smartphone.theme.SmartphoneTheme
import com.nbp.cobblemon_smartphone.tmcloud.TmCloudSavedData
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import java.util.UUID

/**
 * HD TM Cloud app built on [HdPhoneScreen] for storing Cobblemon 1.8.0+
 * Technical Machines (`TECHNICAL_MACHINE`) and Blank TMs (`BLANK_TM`),
 * with party Pokémon filtering and direct TM teaching.
 */
class TmCloudScreen(
    color: SmartphoneColor,
    smartphoneStack: ItemStack? = null,
    scaleOverride: Float? = null
) : HdPhoneScreen(
    color,
    smartphoneStack,
    Component.translatable("cobblemon_smartphone.screen.tm_cloud"),
    scaleOverride
) {
    override val viewportMode: ViewportMode = ViewportMode.Large
    override val showBezelHdBadge: Boolean = true

    private enum class ViewFilter {
        CLOUD,
        INVENTORY,
        ALL,
        PARTY
    }

    private enum class CategoryFilter(val id: String?, val langKey: String) {
        ALL(null, "cobblemon_smartphone.tm_cloud.filter_all"),
        PHYSICAL("physical", "cobblemon_smartphone.tm_cloud.cat_physical"),
        SPECIAL("special", "cobblemon_smartphone.tm_cloud.cat_special"),
        STATUS("status", "cobblemon_smartphone.tm_cloud.cat_status")
    }

    private enum class SortMode(val langKey: String) {
        NAME("cobblemon_smartphone.tm_cloud.sort_name"),
        COUNT("cobblemon_smartphone.tm_cloud.sort_count"),
        POWER("cobblemon_smartphone.tm_cloud.sort_power"),
        TYPE("cobblemon_smartphone.tm_cloud.sort_type")
    }

    private var activeFilter: ViewFilter = ViewFilter.CLOUD
    private var lastBrowseFilter: ViewFilter = ViewFilter.CLOUD
    private var selectedPokemonUuid: UUID? = null
    private var hideAlreadyKnown: Boolean = false
    private var selectedTypeFilter: String? = null
    private var selectedCategoryFilter: CategoryFilter = CategoryFilter.ALL
    private var sortMode: SortMode = SortMode.NAME
    private var showFilterPanel: Boolean = false

    private val blankTmStack by lazy { ItemStack(CobblemonItems.BLANK_TM) }
    private val tmStackCache = HashMap<String, ItemStack>()
    private val partyModelStates = Array(6) { FloatingState() }
    private val bannerModelState = FloatingState()

    override fun init() {
        super.init()
        RequestTmCloudSyncPacket().sendToServer()
    }

    override fun onBackPressed() {
        if (showFilterPanel) {
            showFilterPanel = false
            return
        }
        if (activeFilter == ViewFilter.PARTY) {
            activeFilter = lastBrowseFilter
            return
        }
        super.onBackPressed()
    }

    override fun buildContent(theme: SmartphoneTheme, builder: HdBuilder) {
        consumeTeachFeedback()

        val cloudTms = TmCloudClientState.tmCounts
        val cloudBlanks = TmCloudClientState.blankTmCount
        val (invBlanks, invTms) = scanPlayerInventory()

        val partySlots = CobblemonClient.storage.party.slots
        val selectedPokemon = selectedPokemonUuid?.let { uuid ->
            partySlots.firstOrNull { it != null && it.uuid == uuid }
        }
        if (selectedPokemonUuid != null && selectedPokemon == null) {
            selectedPokemonUuid = null
        }

        val totalCloudTms = cloudTms.values.sum()
        val totalCloud = totalCloudTms + cloudBlanks
        val totalInv = invTms.values.sum() + invBlanks

        // Floating island header with embedded view selector tabs
        builder.appHeader(
            title = tr("cobblemon_smartphone.screen.tm_cloud"),
            subtitle = "$totalCloud ${tr("cobblemon_smartphone.tm_cloud.items_label")} • ${cloudTms.size} ${tr("cobblemon_smartphone.tm_cloud.types_label")}",
            icon = HdIconAtlas.Icon.GLOBE,
            iconColor = HdColorSpec.Token("primary"),
            bottomContent = { b ->
                b.row(gap = 3.5f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { tabs ->
                    tabs.pill(
                        label = "${tr("cobblemon_smartphone.tm_cloud.filter_cloud")} ($totalCloud)",
                        active = activeFilter == ViewFilter.CLOUD,
                        onClick = {
                            playClickSound()
                            activeFilter = ViewFilter.CLOUD
                            lastBrowseFilter = ViewFilter.CLOUD
                        }
                    ) {
                        fontSizeDp = 7.3f
                        padding = HdPadding.symmetric(horizontal = 5.5f, vertical = 2.6f)
                    }
                    tabs.pill(
                        label = "${tr("cobblemon_smartphone.tm_cloud.filter_inventory")} ($totalInv)",
                        active = activeFilter == ViewFilter.INVENTORY,
                        onClick = {
                            playClickSound()
                            activeFilter = ViewFilter.INVENTORY
                            lastBrowseFilter = ViewFilter.INVENTORY
                        }
                    ) {
                        fontSizeDp = 7.3f
                        padding = HdPadding.symmetric(horizontal = 5.5f, vertical = 2.6f)
                    }
                    tabs.pill(
                        label = tr("cobblemon_smartphone.tm_cloud.filter_all"),
                        active = activeFilter == ViewFilter.ALL,
                        onClick = {
                            playClickSound()
                            activeFilter = ViewFilter.ALL
                            lastBrowseFilter = ViewFilter.ALL
                        }
                    ) {
                        fontSizeDp = 7.3f
                        padding = HdPadding.symmetric(horizontal = 5.5f, vertical = 2.6f)
                    }
                    tabs.pill(
                        label = if (selectedPokemon != null) {
                            "${tr("cobblemon_smartphone.tm_cloud.filter_party")} •"
                        } else {
                            tr("cobblemon_smartphone.tm_cloud.filter_party")
                        },
                        icon = HdIconAtlas.Icon.USERS,
                        active = activeFilter == ViewFilter.PARTY,
                        onClick = {
                            playClickSound()
                            activeFilter = ViewFilter.PARTY
                            showFilterPanel = false
                        }
                    ) {
                        fontSizeDp = 7.3f
                        padding = HdPadding.symmetric(horizontal = 5.5f, vertical = 2.6f)
                    }
                }
            }
        ) { hb ->
            if (TmMachineAction.isEnabled()) {
                hb.button(
                    label = tr("cobblemon_smartphone.tm_cloud.open_machine"),
                    icon = HdIconAtlas.Icon.SPARKLES,
                    variant = ButtonNode.Variant.SECONDARY,
                    fontSize = 7.3f,
                    radius = 7f,
                    onClick = {
                        playClickSound()
                        OpenTmMachinePacket().sendToServer()
                        Minecraft.getInstance().setScreen(null)
                    }
                ) {
                    padding = HdPadding.symmetric(horizontal = 5.5f, vertical = 3.5f)
                    tooltip = tr("cobblemon_smartphone.tm_cloud.open_machine_tooltip")
                }
            }
            hb.button(
                label = if (totalInv > 0) "${tr("cobblemon_smartphone.tm_cloud.deposit_all")} ($totalInv)"
                else tr("cobblemon_smartphone.tm_cloud.deposit_all"),
                icon = HdIconAtlas.Icon.PLUS,
                variant = ButtonNode.Variant.PRIMARY,
                fontSize = 7.3f,
                radius = 7f,
                enabled = totalInv > 0,
                onClick = {
                    playClickSound()
                    TmCloudDepositPacket(TmCloudDepositPacket.Mode.ALL, all = true).sendToServer()
                }
            ) {
                padding = HdPadding.symmetric(horizontal = 6f, vertical = 3.5f)
                tooltip = tr("cobblemon_smartphone.tm_cloud.deposit_all_tooltip")
            }
        }

        // Dedicated Party Pokémon selector tab
        if (activeFilter == ViewFilter.PARTY) {
            buildPartyTab(builder, partySlots, selectedPokemon, cloudTms, invTms)
            return
        }

        val query = stateStore.getInputText(SEARCH_INPUT_ID).trim().lowercase()
        val hasExtraFilter = selectedTypeFilter != null ||
            selectedCategoryFilter != CategoryFilter.ALL ||
            sortMode != SortMode.NAME

        // Collect base entries before type/category filters so we can populate available types
        val allKeys = LinkedHashSet<String>().apply {
            if (activeFilter != ViewFilter.INVENTORY) addAll(cloudTms.keys)
            if (activeFilter != ViewFilter.CLOUD) addAll(invTms.keys)
        }

        val pokemonTmSet: Set<MoveTemplate>? = selectedPokemon?.form?.moves?.tmMoves?.toSet()
        val pokemonKnownSet: Set<MoveTemplate> = if (selectedPokemon != null) {
            HashSet<MoveTemplate>().apply {
                addAll(selectedPokemon.moveSet.getMoveTemplates())
                addAll(selectedPokemon.allAccessibleMoves)
            }
        } else {
            emptySet()
        }

        val rawEntries = allKeys.mapNotNull { key ->
            val move = Moves.getByName(key) ?: return@mapNotNull null
            if (pokemonTmSet != null && move !in pokemonTmSet) return@mapNotNull null
            TmEntry(
                moveKey = key,
                move = move,
                displayName = move.displayName.string,
                description = resolveMoveDescription(move),
                typeId = move.elementalType.name.lowercase(),
                typeDisplay = move.elementalType.displayName.string,
                typeColor = opaqueRgb(move.elementalType.hue),
                categoryId = move.damageCategory.name.lowercase(),
                categoryDisplay = move.damageCategory.displayName.string,
                cloudCount = cloudTms[key] ?: 0,
                invCount = invTms[key] ?: 0,
                alreadyKnown = selectedPokemon != null && move in pokemonKnownSet
            )
        }

        // Selected party Pokémon banner with live preview
        if (selectedPokemon != null) {
            val learnableNow = rawEntries.count { !it.alreadyKnown }
            val alreadyKnownCount = rawEntries.count { it.alreadyKnown }
            buildSelectedPokemonBanner(
                builder = builder,
                pokemon = selectedPokemon,
                learnableCount = learnableNow,
                alreadyKnownCount = alreadyKnownCount
            )
        }

        // Available elemental types for filter chips
        val availableTypes = rawEntries
            .distinctBy { it.typeId }
            .sortedBy { it.typeDisplay.lowercase() }

        if (selectedTypeFilter != null && availableTypes.none { it.typeId == selectedTypeFilter }) {
            selectedTypeFilter = null
        }

        // Search + Filter toggle row
        builder.column(
            gap = 4f,
            padding = HdPadding.symmetric(horizontal = 7f, vertical = 3f),
            width = HdSizeSpec.Fill
        ) { bar ->
            bar.row(gap = 4f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { searchRow ->
                searchRow.textInput(
                    inputId = SEARCH_INPUT_ID,
                    placeholder = tr("cobblemon_smartphone.tm_cloud.search"),
                    maxLength = 64
                ) {
                    width = HdSizeSpec.Weight(1f)
                    fontSizeDp = 8.4f
                    padding = HdPadding.symmetric(horizontal = 7.5f, vertical = 4f)
                }
                searchRow.button(
                    label = "",
                    icon = HdIconAtlas.Icon.FILTER,
                    variant = if (showFilterPanel || hasExtraFilter) ButtonNode.Variant.PRIMARY else ButtonNode.Variant.SECONDARY,
                    fontSize = 8f,
                    radius = 7f,
                    onClick = {
                        playClickSound()
                        showFilterPanel = !showFilterPanel
                    }
                ) {
                    padding = HdPadding.symmetric(horizontal = 6.5f, vertical = 4.5f)
                    tooltip = tr("cobblemon_smartphone.tm_cloud.filters_tooltip")
                }
            }

            if (showFilterPanel) {
                buildFilterPanel(bar, availableTypes)
            }
        }

        // Apply search, type, category, known-move filters and sorting
        val filtered = rawEntries.filter { entry ->
            if (selectedPokemon != null && hideAlreadyKnown && entry.alreadyKnown) return@filter false
            if (selectedTypeFilter != null && entry.typeId != selectedTypeFilter) return@filter false
            val catId = selectedCategoryFilter.id
            if (catId != null && entry.categoryId != catId) return@filter false
            if (query.isNotEmpty()) {
                val matches = entry.displayName.lowercase().contains(query) ||
                    entry.moveKey.contains(query) ||
                    entry.typeDisplay.lowercase().contains(query) ||
                    entry.typeId.contains(query) ||
                    entry.categoryDisplay.lowercase().contains(query) ||
                    entry.description.lowercase().contains(query)
                if (!matches) return@filter false
            }
            true
        }.let { list ->
            val baseComparator: Comparator<TmEntry> = when (sortMode) {
                SortMode.NAME -> compareBy { it.displayName.lowercase() }
                SortMode.COUNT -> compareByDescending<TmEntry> { it.cloudCount + it.invCount }
                    .thenBy { it.displayName.lowercase() }
                SortMode.POWER -> compareByDescending<TmEntry> { it.move.power }
                    .thenBy { it.displayName.lowercase() }
                SortMode.TYPE -> compareBy<TmEntry> { it.typeDisplay.lowercase() }
                    .thenBy { it.displayName.lowercase() }
            }
            if (selectedPokemon != null) {
                list.sortedWith(compareBy<TmEntry> { it.alreadyKnown }.then(baseComparator))
            } else {
                list.sortedWith(baseComparator)
            }
        }

        val blankMatchesQuery = selectedPokemon == null &&
            selectedTypeFilter == null &&
            selectedCategoryFilter == CategoryFilter.ALL &&
            (query.isEmpty() ||
                "blank".contains(query) ||
                "branco".contains(query) ||
                tr("cobblemon_smartphone.tm_cloud.blank_tm").lowercase().contains(query))

        val showBlankCard = blankMatchesQuery && (
            activeFilter == ViewFilter.ALL ||
                (activeFilter == ViewFilter.CLOUD && (cloudBlanks > 0 || invBlanks > 0)) ||
                (activeFilter == ViewFilter.INVENTORY && invBlanks > 0)
            )

        builder.scroll(
            scrollId = LIST_SCROLL_ID,
            gap = 6f,
            padding = HdPadding.only(left = 7f, right = 7f, top = 2f, bottom = 7f)
        ) { list ->
            if (showBlankCard) {
                buildBlankTmCard(list, cloudBlanks, invBlanks)
            }

            if (filtered.isEmpty() && !showBlankCard) {
                val isFiltering = query.isNotEmpty() ||
                    selectedTypeFilter != null ||
                    selectedCategoryFilter != CategoryFilter.ALL ||
                    (selectedPokemon != null && hideAlreadyKnown)
                val emptyTitle = when {
                    selectedPokemon != null && !isFiltering -> tr("cobblemon_smartphone.tm_cloud.party_no_compatible_title")
                    isFiltering -> tr("cobblemon_smartphone.tm_cloud.no_results")
                    else -> tr("cobblemon_smartphone.tm_cloud.empty_title")
                }
                val emptyDesc = when {
                    selectedPokemon != null && !isFiltering -> Component.translatable(
                        "cobblemon_smartphone.tm_cloud.party_no_compatible_desc",
                        selectedPokemon.getDisplayName().string
                    ).string
                    !isFiltering -> tr("cobblemon_smartphone.tm_cloud.empty_desc")
                    else -> null
                }
                list.emptyState(
                    title = emptyTitle,
                    description = emptyDesc,
                    icon = if (selectedPokemon != null) HdIconAtlas.Icon.USERS else HdIconAtlas.Icon.GLOBE,
                    actionLabel = when {
                        isFiltering -> tr("cobblemon_smartphone.tm_cloud.clear_filters")
                        selectedPokemon != null -> tr("cobblemon_smartphone.tm_cloud.party_change")
                        else -> null
                    },
                    actionIcon = if (isFiltering) HdIconAtlas.Icon.REFRESH else if (selectedPokemon != null) HdIconAtlas.Icon.USERS else null,
                    onAction = when {
                        isFiltering -> {
                            {
                                playClickSound()
                                selectedTypeFilter = null
                                selectedCategoryFilter = CategoryFilter.ALL
                                hideAlreadyKnown = false
                                stateStore.input(SEARCH_INPUT_ID).apply {
                                    text = ""
                                    cursor = 0
                                    selectionAnchor = null
                                }
                            }
                        }
                        selectedPokemon != null -> {
                            {
                                playClickSound()
                                activeFilter = ViewFilter.PARTY
                            }
                        }
                        else -> null
                    }
                )
            } else {
                for (entry in filtered) {
                    buildTmCard(list, entry, selectedPokemon)
                }
            }
        }
    }

    private fun buildPartyTab(
        builder: HdBuilder,
        partySlots: List<Pokemon?>,
        selectedPokemon: Pokemon?,
        cloudTms: Map<String, Int>,
        invTms: Map<String, Int>
    ) {
        val ownedMoves = LinkedHashSet<MoveTemplate>().apply {
            for (k in cloudTms.keys) Moves.getByName(k)?.let { add(it) }
            for (k in invTms.keys) Moves.getByName(k)?.let { add(it) }
        }
        val activeParty = partySlots.mapIndexedNotNull { idx, mon -> if (mon != null) idx to mon else null }

        builder.scroll(
            scrollId = PARTY_SCROLL_ID,
            gap = 6f,
            padding = HdPadding.only(left = 7f, right = 7f, top = 4f, bottom = 7f)
        ) { body ->
            // Info card / clear selection bar
            body.card(
                gap = 4f,
                padding = HdPadding.symmetric(horizontal = 8.5f, vertical = 6.5f),
                radius = 9f,
                shadowBlur = 3f
            ) { info ->
                info.row(gap = 6f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { row ->
                    row.column(gap = 1f, width = HdSizeSpec.Weight(1f)) { txt ->
                        txt.text(
                            text = tr("cobblemon_smartphone.tm_cloud.party_header"),
                            size = 9.0f,
                            weight = HdTextLayout.Weight.BOLD,
                            color = HdColorSpec.Token("text_dark")
                        )
                        txt.text(
                            text = tr("cobblemon_smartphone.tm_cloud.party_subtitle"),
                            size = 7.4f,
                            color = HdColorSpec.Token("text_dark_muted"),
                            wrap = true
                        ) {
                            width = HdSizeSpec.Fill
                        }
                    }
                    if (selectedPokemon != null) {
                        row.button(
                            label = tr("cobblemon_smartphone.tm_cloud.party_clear"),
                            icon = HdIconAtlas.Icon.CLOSE,
                            variant = ButtonNode.Variant.SECONDARY,
                            fontSize = 7.3f,
                            radius = 6.5f,
                            onClick = {
                                playClickSound()
                                selectedPokemonUuid = null
                                activeFilter = lastBrowseFilter
                            }
                        ) {
                            padding = HdPadding.symmetric(horizontal = 6f, vertical = 3.5f)
                        }
                    }
                }
            }

            if (activeParty.isEmpty()) {
                body.emptyState(
                    title = tr("cobblemon_smartphone.tm_cloud.party_empty_title"),
                    description = tr("cobblemon_smartphone.tm_cloud.party_empty_desc"),
                    icon = HdIconAtlas.Icon.USERS
                )
                return@scroll
            }

            body.grid(columns = 2, colGap = 6f, rowGap = 6f, width = HdSizeSpec.Fill) { grid ->
                for ((slotIdx, mon) in activeParty) {
                    val isSelected = selectedPokemon?.uuid == mon.uuid
                    val primaryColor = opaqueRgb(mon.primaryType.hue)
                    val secondaryType = mon.secondaryType

                    val tmSet = mon.form.moves.tmMoves.toSet()
                    val knownSet = HashSet<MoveTemplate>().apply {
                        addAll(mon.moveSet.getMoveTemplates())
                        addAll(mon.allAccessibleMoves)
                    }
                    val compatibleOwned = ownedMoves.count { it in tmSet }
                    val learnableNow = ownedMoves.count { it in tmSet && it !in knownSet }

                    val cloudCompatible = cloudTms.keys.any { k ->
                        val m = Moves.getByName(k)
                        m != null && m in tmSet
                    }

                    grid.column(
                        gap = 4f,
                        crossAlign = HdAlign.CENTER,
                        padding = HdPadding.symmetric(horizontal = 7f, vertical = 7f),
                        width = HdSizeSpec.Fill,
                        background = HdBackground(
                            color = if (isSelected) HdColorSpec.Token("primary", 0.14f) else HdColorSpec.Token("surface"),
                            radius = 10f,
                            borderWidth = if (isSelected) 1.4f else 0.85f,
                            borderColor = if (isSelected) HdColorSpec.Token("primary") else HdColorSpec.Token("primary_border"),
                            shadowBlur = 4f,
                            shadowOffsetY = 1.5f,
                            shadowColor = HdColorSpec.Fixed(0x24000000)
                        )
                    ) { tile ->
                        hoverBackground = HdBackground(
                            color = if (isSelected) HdColorSpec.Token("primary", 0.20f) else HdColorSpec.Token("surface_hover"),
                            radius = 10f,
                            borderWidth = if (isSelected) 1.4f else 1.0f,
                            borderColor = HdColorSpec.Token("primary")
                        )
                        onClick = {
                            playClickSound()
                            selectedPokemonUuid = mon.uuid
                            // If user has compatible TMs only in bag, switch to ALL so they see them immediately
                            activeFilter = if (!cloudCompatible && compatibleOwned > 0 && lastBrowseFilter == ViewFilter.CLOUD) {
                                ViewFilter.ALL
                            } else {
                                lastBrowseFilter
                            }
                            stateStore.scroll(LIST_SCROLL_ID).offset = 0f
                        }

                        // Preview box with soft primary-type tint
                        tile.stack(
                            hAlign = HdAlign.CENTER,
                            vAlign = HdAlign.CENTER,
                            width = HdSizeSpec.Fill,
                            height = HdSizeSpec.Fixed(52f)
                        ) { previewBox ->
                            background = HdBackground(
                                color = HdColorSpec.Fixed(withAlpha(primaryColor, 0x22)),
                                radius = 8f,
                                borderWidth = 0.7f,
                                borderColor = HdColorSpec.Fixed(withAlpha(primaryColor, 0x70))
                            )
                            previewBox.pokemonView(
                                speciesId = mon.species.resourceIdentifier.toString(),
                                aspects = mon.aspects,
                                size = 44f,
                                floatingState = partyModelStates[slotIdx.coerceIn(0, 5)],
                                showShinyBadge = true
                            )
                        }

                        // Name & level
                        tile.column(gap = 1f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { nameCol ->
                            nameCol.text(
                                text = mon.getDisplayName().string,
                                size = 8.9f,
                                weight = HdTextLayout.Weight.BOLD,
                                color = HdColorSpec.Token("text_dark"),
                                align = HdAlign.CENTER
                            ) {
                                width = HdSizeSpec.Fill
                            }
                            nameCol.text(
                                text = "Lv. ${mon.level}",
                                size = 7.2f,
                                color = HdColorSpec.Token("text_dark_muted"),
                                align = HdAlign.CENTER
                            )
                        }

                        // Elemental type badges
                        tile.row(gap = 3f, crossAlign = HdAlign.CENTER, mainAlign = HdAlign.CENTER) { typeRow ->
                            buildTypeBadge(typeRow, mon.primaryType.displayName.string, primaryColor)
                            if (secondaryType != null) {
                                buildTypeBadge(typeRow, secondaryType.displayName.string, opaqueRgb(secondaryType.hue))
                            }
                        }

                        // Compatible TM count pill
                        val badgeColor = if (learnableNow > 0) 0xFF2E9E6B.toInt() else 0xFF7B8594.toInt()
                        tile.stack(
                            hAlign = HdAlign.CENTER,
                            vAlign = HdAlign.CENTER,
                            padding = HdPadding.symmetric(horizontal = 6f, vertical = 2f),
                            width = HdSizeSpec.Fill
                        ) { countPill ->
                            background = HdBackground(
                                color = HdColorSpec.Fixed(withAlpha(badgeColor, 0x24)),
                                radius = 6f,
                                borderWidth = 0.6f,
                                borderColor = HdColorSpec.Fixed(withAlpha(badgeColor, 0x88))
                            )
                            val label = if (isSelected) {
                                "${tr("cobblemon_smartphone.tm_cloud.party_selected")} • $learnableNow"
                            } else {
                                Component.translatable(
                                    "cobblemon_smartphone.tm_cloud.party_ready_count",
                                    learnableNow
                                ).string
                            }
                            countPill.text(
                                text = label,
                                size = 7.0f,
                                weight = HdTextLayout.Weight.BOLD,
                                color = HdColorSpec.Fixed(badgeColor),
                                align = HdAlign.CENTER
                            )
                        }
                    }
                }
            }
        }
    }

    private fun buildSelectedPokemonBanner(
        builder: HdBuilder,
        pokemon: Pokemon,
        learnableCount: Int,
        alreadyKnownCount: Int
    ) {
        val primaryColor = opaqueRgb(pokemon.primaryType.hue)
        val secondaryType = pokemon.secondaryType

        builder.column(
            padding = HdPadding.only(left = 7f, right = 7f, top = 3f, bottom = 1f),
            width = HdSizeSpec.Fill
        ) { wrap ->
            wrap.column(
                gap = 4.5f,
                padding = HdPadding.symmetric(horizontal = 8f, vertical = 6f),
                width = HdSizeSpec.Fill,
                background = HdBackground(
                    color = HdColorSpec.Token("surface"),
                    radius = 10f,
                    borderWidth = 1.1f,
                    borderColor = HdColorSpec.Token("primary"),
                    shadowBlur = 4f,
                    shadowOffsetY = 1.5f,
                    shadowColor = HdColorSpec.Fixed(0x26000000)
                )
            ) { banner ->
                banner.row(gap = 7f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { row ->
                    // Live 3D Pokémon preview
                    row.stack(
                        hAlign = HdAlign.CENTER,
                        vAlign = HdAlign.CENTER,
                        width = HdSizeSpec.Fixed(40f),
                        height = HdSizeSpec.Fixed(40f)
                    ) { avatarBox ->
                        background = HdBackground(
                            color = HdColorSpec.Fixed(withAlpha(primaryColor, 0x24)),
                            radius = 8f,
                            borderWidth = 0.8f,
                            borderColor = HdColorSpec.Fixed(withAlpha(primaryColor, 0x99))
                        )
                        avatarBox.pokemonView(
                            speciesId = pokemon.species.resourceIdentifier.toString(),
                            aspects = pokemon.aspects,
                            size = 36f,
                            floatingState = bannerModelState,
                            showShinyBadge = true
                        )
                    }

                    // Identity & compatibility summary
                    row.column(gap = 2f, width = HdSizeSpec.Weight(1f)) { info ->
                        info.row(gap = 4f, crossAlign = HdAlign.CENTER) { titleRow ->
                            titleRow.text(
                                text = pokemon.getDisplayName().string,
                                size = 9.4f,
                                weight = HdTextLayout.Weight.BOLD,
                                color = HdColorSpec.Token("text_dark")
                            )
                            titleRow.text(
                                text = "Lv. ${pokemon.level}",
                                size = 7.4f,
                                color = HdColorSpec.Token("text_dark_muted")
                            )
                        }

                        info.row(gap = 3f, crossAlign = HdAlign.CENTER) { types ->
                            buildTypeBadge(types, pokemon.primaryType.displayName.string, primaryColor)
                            if (secondaryType != null) {
                                buildTypeBadge(types, secondaryType.displayName.string, opaqueRgb(secondaryType.hue))
                            }
                        }

                        val summary = if (alreadyKnownCount > 0) {
                            Component.translatable(
                                "cobblemon_smartphone.tm_cloud.party_banner_summary_with_known",
                                learnableCount,
                                alreadyKnownCount
                            ).string
                        } else {
                            Component.translatable(
                                "cobblemon_smartphone.tm_cloud.party_banner_summary",
                                learnableCount
                            ).string
                        }
                        info.text(
                            text = summary,
                            size = 7.1f,
                            color = HdColorSpec.Token("text_dark_muted")
                        )
                    }

                    // Switch / Clear buttons
                    row.column(gap = 3f, crossAlign = HdAlign.END) { btns ->
                        btns.row(gap = 3f, crossAlign = HdAlign.CENTER) { topBtns ->
                            topBtns.button(
                                label = tr("cobblemon_smartphone.tm_cloud.party_change"),
                                variant = ButtonNode.Variant.SECONDARY,
                                fontSize = 7.0f,
                                radius = 6f,
                                onClick = {
                                    playClickSound()
                                    activeFilter = ViewFilter.PARTY
                                }
                            ) {
                                padding = HdPadding.symmetric(horizontal = 5.5f, vertical = 2.5f)
                            }
                            topBtns.button(
                                label = "",
                                icon = HdIconAtlas.Icon.CLOSE,
                                variant = ButtonNode.Variant.DANGER,
                                fontSize = 7.0f,
                                radius = 6f,
                                onClick = {
                                    playClickSound()
                                    selectedPokemonUuid = null
                                }
                            ) {
                                padding = HdPadding.symmetric(horizontal = 4.5f, vertical = 2.5f)
                                tooltip = tr("cobblemon_smartphone.tm_cloud.party_clear")
                            }
                        }
                        if (alreadyKnownCount > 0) {
                            btns.pill(
                                label = tr("cobblemon_smartphone.tm_cloud.hide_known"),
                                active = hideAlreadyKnown,
                                onClick = {
                                    playClickSound()
                                    hideAlreadyKnown = !hideAlreadyKnown
                                }
                            ) {
                                fontSizeDp = 6.7f
                                padding = HdPadding.symmetric(horizontal = 5f, vertical = 1.8f)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun buildFilterPanel(bar: HdBuilder, availableTypes: List<TmEntry>) {
        bar.card(
            gap = 5f,
            padding = HdPadding.symmetric(horizontal = 8f, vertical = 6f),
            radius = 9f,
            shadowBlur = 3f
        ) { panel ->
            panel.row(gap = 4f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { row ->
                row.text(
                    text = tr("cobblemon_smartphone.tm_cloud.sort_label"),
                    size = 7.4f,
                    weight = HdTextLayout.Weight.BOLD,
                    color = HdColorSpec.Token("text_dark_muted")
                )
                row.flowRow(hGap = 3f, vGap = 3f, width = HdSizeSpec.Weight(1f)) { flow ->
                    for (mode in SortMode.entries) {
                        flow.pill(
                            label = tr(mode.langKey),
                            active = sortMode == mode,
                            onClick = {
                                playClickSound()
                                sortMode = mode
                            }
                        ) {
                            fontSizeDp = 7.2f
                            padding = HdPadding.symmetric(horizontal = 5.5f, vertical = 2f)
                        }
                    }
                }
            }

            panel.row(gap = 4f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { row ->
                row.text(
                    text = tr("cobblemon_smartphone.tm_cloud.category_label"),
                    size = 7.4f,
                    weight = HdTextLayout.Weight.BOLD,
                    color = HdColorSpec.Token("text_dark_muted")
                )
                row.flowRow(hGap = 3f, vGap = 3f, width = HdSizeSpec.Weight(1f)) { flow ->
                    for (cat in CategoryFilter.entries) {
                        flow.pill(
                            label = tr(cat.langKey),
                            active = selectedCategoryFilter == cat,
                            onClick = {
                                playClickSound()
                                selectedCategoryFilter = cat
                            }
                        ) {
                            fontSizeDp = 7.2f
                            padding = HdPadding.symmetric(horizontal = 5.5f, vertical = 2f)
                        }
                    }
                }
            }

            if (availableTypes.isNotEmpty()) {
                panel.divider(thickness = 0.6f)
                panel.flowRow(hGap = 3.5f, vGap = 3.5f, width = HdSizeSpec.Fill) { flow ->
                    flow.pill(
                        label = tr("cobblemon_smartphone.tm_cloud.all_types"),
                        active = selectedTypeFilter == null,
                        onClick = {
                            playClickSound()
                            selectedTypeFilter = null
                        }
                    ) {
                        fontSizeDp = 7.1f
                        padding = HdPadding.symmetric(horizontal = 5.5f, vertical = 2f)
                    }
                    for (typeEntry in availableTypes) {
                        val active = selectedTypeFilter == typeEntry.typeId
                        flow.stack(
                            hAlign = HdAlign.CENTER,
                            vAlign = HdAlign.CENTER,
                            padding = HdPadding.symmetric(horizontal = 5.5f, vertical = 2f)
                        ) { chip ->
                            background = HdBackground(
                                color = HdColorSpec.Fixed(if (active) typeEntry.typeColor else withAlpha(typeEntry.typeColor, 0x2E)),
                                radius = 6f,
                                borderWidth = if (active) 1.1f else 0.7f,
                                borderColor = HdColorSpec.Fixed(typeEntry.typeColor)
                            )
                            onClick = {
                                playClickSound()
                                selectedTypeFilter = if (active) null else typeEntry.typeId
                            }
                            chip.text(
                                text = typeEntry.typeDisplay.uppercase(),
                                size = 6.9f,
                                weight = HdTextLayout.Weight.BOLD,
                                color = if (active) HdColorSpec.Fixed(0xFFFFFFFF.toInt())
                                else HdColorSpec.Fixed(typeEntry.typeColor)
                            )
                        }
                    }
                }
            }
        }
    }

    private fun buildBlankTmCard(
        list: HdBuilder,
        cloudCount: Int,
        invCount: Int
    ) {
        list.card(
            gap = 5.5f,
            padding = HdPadding.symmetric(horizontal = 8.5f, vertical = 7f),
            radius = 10f,
            shadowBlur = 4f
        ) { card ->
            card.row(gap = 7f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { top ->
                top.stack(
                    hAlign = HdAlign.CENTER,
                    vAlign = HdAlign.CENTER,
                    width = HdSizeSpec.Fixed(28f),
                    height = HdSizeSpec.Fixed(28f)
                ) { well ->
                    background = HdBackground(
                        color = HdColorSpec.Token("surface_alt"),
                        radius = 7f,
                        borderWidth = 0.8f,
                        borderColor = HdColorSpec.Fixed(0x8890A4AE.toInt())
                    )
                    well.itemIcon(blankTmStack, size = 20f, showCount = false)
                }

                top.column(gap = 1.5f, width = HdSizeSpec.Weight(1f)) { info ->
                    info.text(
                        text = tr("cobblemon_smartphone.tm_cloud.blank_tm"),
                        size = 9.5f,
                        weight = HdTextLayout.Weight.BOLD,
                        color = HdColorSpec.Token("text_dark")
                    )
                    info.text(
                        text = tr("cobblemon_smartphone.tm_cloud.blank_tm_desc"),
                        size = 7.4f,
                        color = HdColorSpec.Token("text_dark_muted"),
                        wrap = true
                    ) {
                        width = HdSizeSpec.Fill
                    }
                }

                top.column(gap = 1.5f, crossAlign = HdAlign.END) { qtyCol ->
                    qtyCol.stack(
                        hAlign = HdAlign.CENTER,
                        vAlign = HdAlign.CENTER,
                        padding = HdPadding.symmetric(horizontal = 6f, vertical = 2f)
                    ) { pill ->
                        background = HdBackground(
                            color = HdColorSpec.Token("primary", if (cloudCount > 0) 0.16f else 0.08f),
                            radius = 6f
                        )
                        pill.text(
                            text = "x$cloudCount",
                            size = 8.8f,
                            weight = HdTextLayout.Weight.BOLD,
                            color = if (cloudCount > 0) HdColorSpec.Token("primary") else HdColorSpec.Token("text_dark_muted")
                        )
                    }
                    if (invCount > 0) {
                        qtyCol.text(
                            text = "${tr("cobblemon_smartphone.tm_cloud.in_bag")}: $invCount",
                            size = 6.9f,
                            color = HdColorSpec.Token("text_dark_muted")
                        )
                    }
                }
            }

            if (invCount > 0 || cloudCount > 0) {
                card.divider(thickness = 0.6f)
                buildActionFooter(
                    parent = card,
                    cloudCount = cloudCount,
                    invCount = invCount,
                    onDepositOne = {
                        TmCloudDepositPacket(TmCloudDepositPacket.Mode.SINGLE_BLANK, all = false).sendToServer()
                    },
                    onDepositAll = {
                        TmCloudDepositPacket(TmCloudDepositPacket.Mode.SINGLE_BLANK, all = true).sendToServer()
                    },
                    onWithdraw = { amount ->
                        TmCloudWithdrawPacket(isBlank = true, moveName = "", count = amount).sendToServer()
                    }
                )
            }
        }
    }

    private fun buildTmCard(
        list: HdBuilder,
        entry: TmEntry,
        selectedPokemon: Pokemon?
    ) {
        val typeColor = entry.typeColor
        val catColor = categoryColor(entry.categoryId)
        val power = entry.move.power.toInt()
        val accuracy = entry.move.accuracy.toInt()
        val pp = entry.move.pp
        val maxPp = entry.move.maxPp
        val priority = entry.move.priority

        list.card(
            gap = 5.5f,
            padding = HdPadding.symmetric(horizontal = 8.5f, vertical = 7f),
            radius = 10f,
            shadowBlur = 4f
        ) { card ->
            // Header row: colored TM disc item + move name & badges + stored quantity
            card.row(gap = 7f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { top ->
                top.stack(
                    hAlign = HdAlign.CENTER,
                    vAlign = HdAlign.CENTER,
                    width = HdSizeSpec.Fixed(28f),
                    height = HdSizeSpec.Fixed(28f)
                ) { well ->
                    background = HdBackground(
                        color = HdColorSpec.Fixed(withAlpha(typeColor, 0x26)),
                        radius = 7f,
                        borderWidth = 0.9f,
                        borderColor = HdColorSpec.Fixed(withAlpha(typeColor, 0xAA))
                    )
                    well.itemIcon(cachedTmStack(entry.moveKey, entry.move), size = 20f, showCount = false)
                }

                top.column(gap = 2.5f, width = HdSizeSpec.Weight(1f)) { info ->
                    info.text(
                        text = entry.displayName,
                        size = 9.6f,
                        weight = HdTextLayout.Weight.BOLD,
                        color = HdColorSpec.Token("text_dark"),
                        wrap = true
                    ) {
                        width = HdSizeSpec.Fill
                    }

                    info.row(gap = 3.5f, crossAlign = HdAlign.CENTER) { badges ->
                        buildTypeBadge(badges, entry.typeDisplay, typeColor)
                        buildTypeBadge(badges, entry.categoryDisplay, catColor)

                        if (priority != 0) {
                            val prioText = if (priority > 0) "+$priority" else "$priority"
                            val prioColor = if (priority > 0) 0xFF2E9E6B.toInt() else 0xFFC75B5B.toInt()
                            badges.stack(
                                hAlign = HdAlign.CENTER,
                                vAlign = HdAlign.CENTER,
                                padding = HdPadding.symmetric(horizontal = 4.5f, vertical = 1.4f)
                            ) { pill ->
                                background = HdBackground(
                                    color = HdColorSpec.Fixed(withAlpha(prioColor, 0x26)),
                                    radius = 4.5f,
                                    borderWidth = 0.6f,
                                    borderColor = HdColorSpec.Fixed(withAlpha(prioColor, 0x99))
                                )
                                tooltip = "${tr("cobblemon_smartphone.tm_cloud.stat_priority")}: $prioText"
                                pill.text(
                                    text = "${tr("cobblemon_smartphone.tm_cloud.prio_short")} $prioText",
                                    size = 6.5f,
                                    weight = HdTextLayout.Weight.BOLD,
                                    color = HdColorSpec.Fixed(prioColor)
                                )
                            }
                        }
                    }
                }

                top.column(gap = 1.5f, crossAlign = HdAlign.END) { qtyCol ->
                    qtyCol.stack(
                        hAlign = HdAlign.CENTER,
                        vAlign = HdAlign.CENTER,
                        padding = HdPadding.symmetric(horizontal = 6f, vertical = 2f)
                    ) { pill ->
                        background = HdBackground(
                            color = HdColorSpec.Token("primary", if (entry.cloudCount > 0) 0.16f else 0.08f),
                            radius = 6f
                        )
                        pill.text(
                            text = "x${entry.cloudCount}",
                            size = 8.8f,
                            weight = HdTextLayout.Weight.BOLD,
                            color = if (entry.cloudCount > 0) HdColorSpec.Token("primary") else HdColorSpec.Token("text_dark_muted")
                        )
                    }
                    if (entry.invCount > 0) {
                        qtyCol.text(
                            text = "${tr("cobblemon_smartphone.tm_cloud.in_bag")}: ${entry.invCount}",
                            size = 6.9f,
                            color = HdColorSpec.Token("text_dark_muted")
                        )
                    }
                }
            }

            // Stats strip: Power | Accuracy | PP
            card.row(
                gap = 4f,
                crossAlign = HdAlign.CENTER,
                padding = HdPadding.symmetric(horizontal = 6f, vertical = 4f),
                width = HdSizeSpec.Fill,
                background = HdBackground(
                    color = HdColorSpec.Token("surface_alt"),
                    radius = 6.5f
                )
            ) { stats ->
                val powerText = if (power <= 0) "—" else power.toString()
                val accText = if (accuracy <= 0) "∞" else "$accuracy%"
                val ppText = "$pp"

                buildStatCell(
                    row = stats,
                    label = tr("cobblemon_smartphone.tm_cloud.stat_power"),
                    value = powerText,
                    valueColor = if (power >= 90) HdColorSpec.Fixed(typeColor) else HdColorSpec.Token("text_dark")
                )
                stats.divider(thickness = 0.6f, vertical = true)
                buildStatCell(
                    row = stats,
                    label = tr("cobblemon_smartphone.tm_cloud.stat_accuracy"),
                    value = accText,
                    valueColor = HdColorSpec.Token("text_dark")
                )
                stats.divider(thickness = 0.6f, vertical = true)
                buildStatCell(
                    row = stats,
                    label = tr("cobblemon_smartphone.tm_cloud.stat_pp"),
                    value = ppText,
                    valueColor = HdColorSpec.Token("text_dark"),
                    tooltipText = "${tr("cobblemon_smartphone.tm_cloud.max_pp")}: $maxPp"
                )
            }

            // Move description
            if (entry.description.isNotBlank()) {
                card.text(
                    text = entry.description,
                    size = 7.7f,
                    color = HdColorSpec.Token("text_dark_muted"),
                    wrap = true
                ) {
                    width = HdSizeSpec.Fill
                }
            }

            // Direct Teach row when a party Pokémon is selected
            if (selectedPokemon != null) {
                card.divider(thickness = 0.6f)
                card.row(gap = 6f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { teachRow ->
                    if (entry.alreadyKnown) {
                        val learnedColor = 0xFF2E9E6B.toInt()
                        teachRow.row(
                            gap = 4f,
                            crossAlign = HdAlign.CENTER,
                            padding = HdPadding.symmetric(horizontal = 7f, vertical = 3.5f),
                            background = HdBackground(
                                color = HdColorSpec.Fixed(withAlpha(learnedColor, 0x22)),
                                radius = 6.5f,
                                borderWidth = 0.7f,
                                borderColor = HdColorSpec.Fixed(withAlpha(learnedColor, 0x88))
                            )
                        ) { knownBadge ->
                            knownBadge.icon(HdIconAtlas.Icon.CHECK, size = 9f, color = HdColorSpec.Fixed(learnedColor))
                            knownBadge.text(
                                text = tr("cobblemon_smartphone.tm_cloud.already_learned"),
                                size = 7.6f,
                                weight = HdTextLayout.Weight.BOLD,
                                color = HdColorSpec.Fixed(learnedColor)
                            )
                        }
                    } else {
                        val canUse = entry.cloudCount > 0 || entry.invCount > 0
                        val player = Minecraft.getInstance().player
                        val isCreative = player?.isCreative == true
                        val infinite = TmCloudClientState.infiniteTmUses
                        val sourceHint = when {
                            isCreative -> tr("cobblemon_smartphone.tm_cloud.teach_hint_creative")
                            infinite -> tr("cobblemon_smartphone.tm_cloud.teach_hint_infinite")
                            entry.cloudCount > 0 -> tr("cobblemon_smartphone.tm_cloud.teach_hint_cloud")
                            else -> tr("cobblemon_smartphone.tm_cloud.teach_hint_bag")
                        }
                        teachRow.text(
                            text = sourceHint,
                            size = 7.2f,
                            color = HdColorSpec.Token("text_dark_muted"),
                            wrap = true
                        ) {
                            width = HdSizeSpec.Weight(1f)
                        }
                        teachRow.button(
                            label = Component.translatable(
                                "cobblemon_smartphone.tm_cloud.teach_button",
                                selectedPokemon.getDisplayName().string
                            ).string,
                            icon = HdIconAtlas.Icon.SPARKLES,
                            variant = ButtonNode.Variant.PRIMARY,
                            fontSize = 7.6f,
                            radius = 6.5f,
                            enabled = canUse,
                            onClick = {
                                playClickSound()
                                TmCloudTeachPacket(
                                    pokemonUuid = selectedPokemon.uuid,
                                    moveName = entry.moveKey,
                                    useInventoryFallback = true
                                ).sendToServer()
                            }
                        ) {
                            padding = HdPadding.symmetric(horizontal = 7.5f, vertical = 3.5f)
                        }
                    }
                }
            }

            // Footer actions: deposit & withdraw
            if (entry.invCount > 0 || entry.cloudCount > 0) {
                card.divider(thickness = 0.6f)
                buildActionFooter(
                    parent = card,
                    cloudCount = entry.cloudCount,
                    invCount = entry.invCount,
                    onDepositOne = {
                        TmCloudDepositPacket(
                            mode = TmCloudDepositPacket.Mode.SINGLE_MOVE,
                            moveName = entry.moveKey,
                            all = false
                        ).sendToServer()
                    },
                    onDepositAll = {
                        TmCloudDepositPacket(
                            mode = TmCloudDepositPacket.Mode.SINGLE_MOVE,
                            moveName = entry.moveKey,
                            all = true
                        ).sendToServer()
                    },
                    onWithdraw = { amount ->
                        TmCloudWithdrawPacket(
                            isBlank = false,
                            moveName = entry.moveKey,
                            count = amount
                        ).sendToServer()
                    }
                )
            }
        }
    }

    private fun buildTypeBadge(row: HdBuilder, label: String, color: Int) {
        row.stack(
            hAlign = HdAlign.CENTER,
            vAlign = HdAlign.CENTER,
            padding = HdPadding.symmetric(horizontal = 5f, vertical = 1.8f)
        ) { pill ->
            background = HdBackground(
                color = HdColorSpec.Fixed(color),
                radius = 4.5f
            )
            pill.text(
                text = label.uppercase(),
                size = 7.2f,
                weight = HdTextLayout.Weight.BOLD,
                color = HdColorSpec.Fixed(0xFFFFFFFF.toInt())
            )
        }
    }

    private fun buildStatCell(
        row: HdBuilder,
        label: String,
        value: String,
        valueColor: HdColorSpec,
        tooltipText: String? = null
    ) {
        row.column(
            gap = 0.5f,
            crossAlign = HdAlign.CENTER,
            width = HdSizeSpec.Weight(1f)
        ) { cell ->
            if (tooltipText != null) tooltip = tooltipText
            cell.text(
                text = label.uppercase(),
                size = 6.3f,
                weight = HdTextLayout.Weight.BOLD,
                color = HdColorSpec.Token("text_dark_muted"),
                align = HdAlign.CENTER
            )
            cell.text(
                text = value,
                size = 8.6f,
                weight = HdTextLayout.Weight.BOLD,
                color = valueColor,
                align = HdAlign.CENTER
            )
        }
    }

    private fun buildActionFooter(
        parent: HdBuilder,
        cloudCount: Int,
        invCount: Int,
        onDepositOne: () -> Unit,
        onDepositAll: () -> Unit,
        onWithdraw: (Int) -> Unit
    ) {
        parent.row(gap = 4f, crossAlign = HdAlign.CENTER, width = HdSizeSpec.Fill) { actions ->
            if (invCount > 0) {
                actions.text(
                    text = tr("cobblemon_smartphone.tm_cloud.deposit_short"),
                    size = 7.0f,
                    weight = HdTextLayout.Weight.BOLD,
                    color = HdColorSpec.Token("text_dark_muted")
                )
                actions.button(
                    label = "+1",
                    variant = ButtonNode.Variant.SECONDARY,
                    fontSize = 7.3f,
                    radius = 5.5f,
                    onClick = {
                        playClickSound()
                        onDepositOne()
                    }
                ) { padding = HdPadding.symmetric(horizontal = 5.5f, vertical = 2.2f) }
                if (invCount > 1) {
                    actions.button(
                        label = "+$invCount",
                        variant = ButtonNode.Variant.PRIMARY,
                        fontSize = 7.3f,
                        radius = 5.5f,
                        onClick = {
                            playClickSound()
                            onDepositAll()
                        }
                    ) { padding = HdPadding.symmetric(horizontal = 5.5f, vertical = 2.2f) }
                }
            }

            actions.spacer(weight = 1f)

            if (cloudCount > 0) {
                actions.text(
                    text = tr("cobblemon_smartphone.tm_cloud.withdraw_short"),
                    size = 7.0f,
                    weight = HdTextLayout.Weight.BOLD,
                    color = HdColorSpec.Token("text_dark_muted")
                )
                val amounts = buildWithdrawButtons(cloudCount)
                for (amt in amounts) {
                    actions.button(
                        label = "-$amt",
                        variant = ButtonNode.Variant.SECONDARY,
                        fontSize = 7.3f,
                        radius = 5.5f,
                        onClick = {
                            playClickSound()
                            onWithdraw(amt)
                        }
                    ) { padding = HdPadding.symmetric(horizontal = 5.5f, vertical = 2.2f) }
                }
            }
        }
    }

    private fun consumeTeachFeedback() {
        val feedback = TmCloudClientState.pollTeachFeedback() ?: return
        val moveDisplay = Moves.getByName(feedback.moveName)?.displayName?.string ?: feedback.moveName
        when (feedback.status) {
            TmCloudTeachResultPacket.Status.SUCCESS -> {
                val key = if (feedback.benched) {
                    "cobblemon_smartphone.tm_cloud.toast_taught_benched"
                } else {
                    "cobblemon_smartphone.tm_cloud.toast_taught"
                }
                stateStore.showToast(
                    message = Component.translatable(key, feedback.pokemonName, moveDisplay).string,
                    kind = HdStateStore.ToastKind.SUCCESS,
                    icon = HdIconAtlas.Icon.SPARKLES
                )
            }
            TmCloudTeachResultPacket.Status.ALREADY_KNOWN -> {
                stateStore.showToast(
                    message = Component.translatable(
                        "cobblemon_smartphone.tm_cloud.toast_already_known",
                        feedback.pokemonName,
                        moveDisplay
                    ).string,
                    kind = HdStateStore.ToastKind.WARNING
                )
            }
            TmCloudTeachResultPacket.Status.CANNOT_LEARN -> {
                stateStore.showToast(
                    message = Component.translatable(
                        "cobblemon_smartphone.tm_cloud.toast_cannot_learn",
                        feedback.pokemonName,
                        moveDisplay
                    ).string,
                    kind = HdStateStore.ToastKind.ERROR
                )
            }
            TmCloudTeachResultPacket.Status.NOT_OWNED -> {
                stateStore.showToast(
                    message = tr("cobblemon_smartphone.tm_cloud.toast_not_owned"),
                    kind = HdStateStore.ToastKind.ERROR
                )
            }
            TmCloudTeachResultPacket.Status.POKEMON_NOT_FOUND -> {
                selectedPokemonUuid = null
                stateStore.showToast(
                    message = tr("cobblemon_smartphone.tm_cloud.toast_pokemon_not_found"),
                    kind = HdStateStore.ToastKind.ERROR
                )
            }
            TmCloudTeachResultPacket.Status.IN_BATTLE -> {
                stateStore.showToast(
                    message = tr("cobblemon_smartphone.tm_cloud.toast_in_battle"),
                    kind = HdStateStore.ToastKind.WARNING
                )
            }
        }
    }

    private fun buildWithdrawButtons(cloudCount: Int): List<Int> {
        val result = ArrayList<Int>(3)
        result.add(1)
        if (cloudCount >= 16) result.add(16)
        if (cloudCount >= 64) {
            result.add(64)
        } else if (cloudCount > 1 && cloudCount != 16) {
            result.add(cloudCount)
        }
        return result
    }

    private fun cachedTmStack(moveKey: String, move: MoveTemplate): ItemStack {
        return tmStackCache.getOrPut(moveKey) { TMMoveComponent.createStack(move) }
    }

    private fun resolveMoveDescription(move: MoveTemplate): String {
        val desc = move.description.string.trim()
        if (desc.isEmpty()) return ""
        if (desc == "cobblemon.move.${move.name}.desc") return ""
        return desc
    }

    private fun scanPlayerInventory(): Pair<Int, Map<String, Int>> {
        val player = Minecraft.getInstance().player ?: return 0 to emptyMap()
        val inv = player.inventory
        var blanks = 0
        val tms = linkedMapOf<String, Int>()
        for (i in 0 until inv.containerSize) {
            val stack = inv.getItem(i)
            if (stack.isEmpty) continue
            when (stack.item) {
                CobblemonItems.BLANK_TM -> blanks += stack.count
                CobblemonItems.TECHNICAL_MACHINE -> {
                    val move = TMMoveComponent.getTMMove(stack) ?: continue
                    val key = TmCloudSavedData.normalizeMove(move.name)
                    tms[key] = (tms[key] ?: 0) + stack.count
                }
            }
        }
        return blanks to tms
    }

    private fun opaqueRgb(rgb: Int): Int = (rgb and 0x00FFFFFF) or 0xFF000000.toInt()

    private fun withAlpha(argb: Int, alpha: Int): Int =
        (argb and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)

    private fun categoryColor(categoryId: String): Int = when (categoryId) {
        "physical" -> 0xFFD96426.toInt()
        "special" -> 0xFF3F6EC7.toInt()
        else -> 0xFF6B7482.toInt()
    }

    private data class TmEntry(
        val moveKey: String,
        val move: MoveTemplate,
        val displayName: String,
        val description: String,
        val typeId: String,
        val typeDisplay: String,
        val typeColor: Int,
        val categoryId: String,
        val categoryDisplay: String,
        val cloudCount: Int,
        val invCount: Int,
        val alreadyKnown: Boolean
    )

    private fun tr(key: String): String = Component.translatable(key).string

    companion object {
        private const val SEARCH_INPUT_ID = "tm_cloud_search"
        private const val LIST_SCROLL_ID = "tm_cloud_list"
        private const val PARTY_SCROLL_ID = "tm_cloud_party"
    }
}
