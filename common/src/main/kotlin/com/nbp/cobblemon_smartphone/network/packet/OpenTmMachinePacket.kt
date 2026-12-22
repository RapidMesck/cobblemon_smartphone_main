package com.nbp.cobblemon_smartphone.network.packet

import com.nbp.cobblemon_smartphone.util.smartphoneResource
import net.minecraft.network.RegistryFriendlyByteBuf

class OpenTmMachinePacket : CobblemonSmartphoneNetworkPacket<OpenTmMachinePacket> {
    companion object {
        val ID = smartphoneResource("open_tm_machine")
        fun decode(@Suppress("UNUSED_PARAMETER") buffer: RegistryFriendlyByteBuf) = OpenTmMachinePacket()
    }

    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {}
}
