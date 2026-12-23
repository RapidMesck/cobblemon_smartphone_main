package com.nbp.cobblemon_smartphone.registry

import com.nbp.cobblemon_smartphone.util.smartphoneResource
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.sounds.SoundEvent

/** Sounds of the mod, listed in `sounds.json`. The files come from `scripts/generate_smartwatch_sounds.py`. */
object CobblemonSmartphoneSounds :
    RegistryProvider<Registry<SoundEvent>, ResourceKey<Registry<SoundEvent>>, SoundEvent>() {

    override val registry: Registry<SoundEvent> = BuiltInRegistries.SOUND_EVENT
    override val resourceKey: ResourceKey<Registry<SoundEvent>> = Registries.SOUND_EVENT

    val SMARTWATCH_CLOSE = sound("smartwatch.close")
    val SMARTWATCH_PAGE = sound("smartwatch.page")
    val SMARTWATCH_SELECT = sound("smartwatch.select")
    val SMARTWATCH_DENIED = sound("smartwatch.denied")

    private fun sound(name: String): SoundEvent = add(name, SoundEvent.createVariableRangeEvent(smartphoneResource(name)))
}
