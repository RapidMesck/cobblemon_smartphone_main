package com.nbp.cobblemon_smartphone.social

/**
 * Simple Voice Chat group type used for smartphone voice calls. Mirrors Simple Voice Chat's
 * `Group.Type` without referencing any SVC classes, so this enum is always safe to load even
 * when Simple Voice Chat is not installed.
 *
 * - [NORMAL]: participants hear each other at any distance and hear nearby players, while nearby
 *   players outside the call cannot hear them.
 * - [OPEN]: participants hear each other at any distance, hear nearby players, and nearby players
 *   outside the call can also hear them (speakerphone / open group).
 * - [ISOLATED]: participants only hear each other (no proximity audio in or out).
 */
enum class CallGroupType(val id: String) {
    NORMAL("normal"),
    OPEN("open"),
    ISOLATED("isolated");

    companion object {
        fun fromConfig(raw: String?): CallGroupType {
            val normalized = raw?.trim()?.lowercase() ?: return NORMAL
            return entries.firstOrNull { it.id == normalized } ?: NORMAL
        }

        fun byOrdinal(ordinal: Int): CallGroupType = entries.getOrElse(ordinal) { NORMAL }
    }
}
