package com.nbp.cobblemon_smartphone.item

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import com.nbp.cobblemon_smartphone.recipe.SmartphoneDyeRecipe
import net.minecraft.SharedConstants
import net.minecraft.core.RegistryAccess
import net.minecraft.core.component.DataComponentPatch
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.server.Bootstrap
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.DyeItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.CraftingBookCategory
import net.minecraft.world.item.crafting.CraftingInput
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.Optional
import javax.imageio.ImageIO
import kotlin.io.path.name

class SmartwatchTest {

    companion object {
        private val RESOURCES = Path.of("src/main/resources")
        private val ASSETS = RESOURCES.resolve("assets/cobblemon_smartphone")
        private val RECIPES = RESOURCES.resolve("data/cobblemon_smartphone/recipe")
        private const val SHADE_COUNT = 4

        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    // The item registry is frozen in unit tests, so a vanilla item stands in for the smartwatch.
    private fun watch(color: SmartphoneColor? = null): ItemStack =
        ItemStack(Items.CLOCK).apply { if (color != null) setSmartwatchColor(color) }

    private fun json(path: Path): JsonObject = JsonParser.parseString(Files.readString(path)).asJsonObject

    @Test
    fun `color round-trips through the base color component and defaults to black`() {
        assertEquals(SmartphoneColor.BLACK, watch().getSmartwatchColor())
        for (color in SmartphoneColor.entries) {
            val stack = watch(color)
            assertEquals(color, stack.getSmartwatchColor())
            assertEquals(color.toDyeColor(), stack.get(DataComponents.BASE_COLOR))
        }
    }

    @Test
    fun `every color has four distinct opaque shades from dark to light`() {
        for (color in SmartphoneColor.entries) {
            val shades = (1..SHADE_COUNT).map { SmartwatchPalette.tint(color, it) }
            assertEquals(SHADE_COUNT, shades.toSet().size, "$color repeats a shade")
            assertTrue(shades.all { (it ushr 24) == 0xFF }, "$color has a translucent shade")
            val luma = shades.map { 299 * (it shr 16 and 0xFF) + 587 * (it shr 8 and 0xFF) + 114 * (it and 0xFF) }
            assertEquals(luma.sorted(), luma, "$color shades are not ordered dark to light")
        }
    }

    @Test
    fun `layers that are not dyeable stay untinted`() {
        for (index in listOf(-1, 0, SHADE_COUNT + 1)) {
            assertEquals(SmartwatchPalette.UNTINTED, SmartwatchPalette.tint(SmartphoneColor.RED, index))
        }
    }

    @Test
    fun `palette matches the smartphone icon of the same color`() {
        for (color in SmartphoneColor.entries) {
            val icon = ImageIO.read(ASSETS.resolve("textures/item/${color.modelName}_smartphone.png").toFile())
            val pixels = buildSet {
                for (y in 0 until icon.height) for (x in 0 until icon.width) add(icon.getRGB(x, y))
            }
            for (index in 1..SHADE_COUNT) {
                val shade = SmartwatchPalette.tint(color, index)
                assertTrue(shade in pixels, "$color shade $index is not in the smartphone icon")
            }
        }
    }

    @Test
    fun `dyeing changes only the color`() {
        val recipe = SmartphoneDyeRecipe(
            CraftingBookCategory.MISC,
            colorOf = { if (it.item == Items.CLOCK) it.getSmartwatchColor() else null },
            recolor = { stack, color -> stack.copyWithCount(1).apply { setSmartwatchColor(color) } }
        )
        val named = watch(SmartphoneColor.RED).apply { set(DataComponents.CUSTOM_NAME, Component.literal("Pulse")) }

        val dyed = recipe.assemble(input(named, DyeColor.CYAN), RegistryAccess.EMPTY)
        assertEquals(SmartphoneColor.CYAN, dyed.getSmartwatchColor())
        assertEquals(Component.literal("Pulse"), dyed.get(DataComponents.CUSTOM_NAME))
        assertEquals(SmartphoneColor.RED, named.getSmartwatchColor(), "the ingredient must not change")

        assertFalse(recipe.matchesInput(input(named, DyeColor.RED)))
        assertFalse(recipe.matchesInput(input(watch(), DyeColor.BLACK)), "an uncolored watch is already black")
    }

    private fun input(stack: ItemStack, dye: DyeColor): CraftingInput =
        CraftingInput.of(2, 1, listOf(stack, ItemStack(DyeItem.byColor(dye))))

    @Test
    fun `apricorn recipes craft a watch of the matching color`() {
        val recipes = Files.list(RECIPES).use { files -> files.filter { it.name.startsWith("smartwatch_") }.toList() }
        assertEquals(7, recipes.size)
        for (path in recipes) {
            val color = path.name.removePrefix("smartwatch_").removeSuffix(".json")
            val recipe = json(path)
            assertEquals("cobblemon:${color}_apricorn", recipe.path("key", "C").get("item").asString)
            val result = recipe.getAsJsonObject("result")
            assertEquals("cobblemon_smartphone:smartwatch", result.get("id").asString)

            val patch = DataComponentPatch.CODEC.parse(JsonOps.INSTANCE, result.get("components")).getOrThrow()
            assertEquals(Optional.of(DyeColor.byName(color, null)!!), patch.get(DataComponents.BASE_COLOR))
        }
    }

    private fun JsonObject.path(vararg keys: String): JsonObject =
        keys.fold(this) { json, key -> json.getAsJsonObject(key) }

    @Test
    fun `models only reference existing textures and known tint indices`() {
        for (model in listOf("smartwatch", "smartwatch_3d")) {
            val textures = json(ASSETS.resolve("models/item/$model.json")).getAsJsonObject("textures")
            for ((_, texture) in textures.entrySet()) {
                val file = ASSETS.resolve("textures/${texture.asString.substringAfter(':')}.png")
                assertTrue(Files.exists(file), "$model references missing texture $file")
            }
        }
        for (element in json(ASSETS.resolve("models/item/smartwatch_3d.json")).getAsJsonArray("elements")) {
            val box = element.asJsonObject
            for (corner in listOf("from", "to")) {
                assertTrue(box.getAsJsonArray(corner).all { it.asFloat in -16f..32f })
            }
            for ((_, face) in box.getAsJsonObject("faces").entrySet()) {
                assertNotNull(face.asJsonObject.get("uv"))
                val tint = face.asJsonObject.get("tintindex")?.asInt ?: continue
                assertTrue(tint in 1..SHADE_COUNT)
            }
        }
    }
}
