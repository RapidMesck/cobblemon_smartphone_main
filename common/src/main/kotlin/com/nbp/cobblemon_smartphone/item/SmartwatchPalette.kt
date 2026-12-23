package com.nbp.cobblemon_smartphone.item

/**
 * Case shades of the smartwatch for each color, sampled from the smartphone icons so a watch and a
 * phone of the same color match exactly.
 *
 * The smartwatch models are painted with one white mask per shade (see
 * `scripts/generate_smartwatch_assets.py`), so the tint index selects the shade: 1 = edge,
 * 2 = shadow, 3 = base, 4 = light. Any other index is an untinted layer (bezel, metal, screen).
 */
object SmartwatchPalette {
    const val UNTINTED = -1

    private val shades: Map<SmartphoneColor, IntArray> = mapOf(
        SmartphoneColor.WHITE to intArrayOf(0x534D52, 0xB1AAB0, 0xCFCBCF, 0xE9E6E9),
        SmartphoneColor.ORANGE to intArrayOf(0x543410, 0xB26E21, 0xD28228, 0xDA913E),
        SmartphoneColor.MAGENTA to intArrayOf(0x581F4F, 0xBE46AA, 0xCA69BA, 0xD486C7),
        SmartphoneColor.LIGHT_BLUE to intArrayOf(0x236671, 0x70C5D2, 0x9DD7E0, 0xC2E6EB),
        SmartphoneColor.YELLOW to intArrayOf(0x764405, 0xD88F18, 0xEFB415, 0xF8D332),
        SmartphoneColor.LIME to intArrayOf(0x307614, 0x52C923, 0x62DB33, 0x74DF4A),
        SmartphoneColor.PINK to intArrayOf(0x7F133B, 0xD15587, 0xDD80B8, 0xE89DC9),
        SmartphoneColor.GRAY to intArrayOf(0x352B33, 0x6F646D, 0x807980, 0x8F8A8F),
        SmartphoneColor.LIGHT_GRAY to intArrayOf(0x3E393D, 0x847F83, 0x9B989B, 0xAEACAE),
        SmartphoneColor.CYAN to intArrayOf(0x213F4D, 0x4789A7, 0x609EBA, 0x79ADC5),
        SmartphoneColor.PURPLE to intArrayOf(0x401848, 0x8C349D, 0xA53EBA, 0xB252C5),
        SmartphoneColor.BLUE to intArrayOf(0x1A3046, 0x0C5DB2, 0x2473E2, 0x3789FD),
        SmartphoneColor.BROWN to intArrayOf(0x3D2C1A, 0x855F39, 0x9D7043, 0xB27F4C),
        SmartphoneColor.GREEN to intArrayOf(0x223B0C, 0x368900, 0x4BAC00, 0x60C10D),
        SmartphoneColor.RED to intArrayOf(0x6D1818, 0xB92929, 0xDC4A2E, 0xFF5A3A),
        SmartphoneColor.BLACK to intArrayOf(0x1C1E23, 0x394152, 0x4F5870, 0x656C8B)
    )

    /** ARGB tint of the given layer, or [UNTINTED] when the layer is not dyeable. */
    fun tint(color: SmartphoneColor, tintIndex: Int): Int {
        val rgb = shades.getValue(color).getOrNull(tintIndex - 1) ?: return UNTINTED
        return (0xFF shl 24) or rgb
    }
}
