package com.nbp.cobblemon_smartphone.client.smartwatch

import com.nbp.cobblemon_smartphone.registry.CobblemonSmartphoneSounds
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.player.Player

/** Plays the sounds of the watch, heard only by the player who uses it. Opening the wheel and aiming are silent. */
object SmartwatchSounds {
    private const val VOLUME = 0.5f

    /** Three semitones below the sound of going forward. */
    private const val PAGE_BACK_PITCH = 0.841f

    fun close() = play(CobblemonSmartphoneSounds.SMARTWATCH_CLOSE)

    fun select() = play(CobblemonSmartphoneSounds.SMARTWATCH_SELECT)

    fun denied() = play(CobblemonSmartphoneSounds.SMARTWATCH_DENIED)

    fun page(forward: Boolean) = play(CobblemonSmartphoneSounds.SMARTWATCH_PAGE, if (forward) 1f else PAGE_BACK_PITCH)

    private fun play(sound: SoundEvent, pitch: Float = 1f) {
        val player = Minecraft.getInstance().player ?: return
        Minecraft.getInstance().soundManager.play(OwnSound(sound, pitch, player))
    }

    /** Follows the player, so it isn't left behind and the subtitles don't point somewhere else. */
    private class OwnSound(sound: SoundEvent, pitch: Float, private val player: Player) :
        AbstractTickableSoundInstance(sound, SoundSource.PLAYERS, RandomSource.create()) {

        init {
            this.volume = VOLUME
            this.pitch = pitch
            attenuation = SoundInstance.Attenuation.NONE
            tick()
        }

        override fun tick() {
            x = player.x
            y = player.y
            z = player.z
        }
    }
}
