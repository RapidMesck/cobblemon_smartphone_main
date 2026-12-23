package com.nbp.cobblemon_smartphone.client.notification

/** The notifications of the player in the order they are shown, and how long each one has left. */
class NotificationQueue(private val maxVisible: Int = MAX_VISIBLE) {

    class Entry internal constructor(card: NotificationCard, internal val order: Long) {
        var card: NotificationCard = card
            internal set
        var ageMs: Long = 0
            internal set

        /** Time left, or null when the card has no end. */
        val leftMs: Long? get() = card.lifetimeMs?.let { (it - ageMs).coerceAtLeast(0) }
    }

    private val entries = mutableListOf<Entry>()
    private var nextOrder = 0L

    /** How many news cards are shown when nothing else is. */
    var newsLimit = MAX_NEWS

    /** Every card, the first on top. */
    fun all(): List<Entry> = entries

    /**
     * Only these are on the screen, the others wait for their turn. News makes room for what needs the player,
     * so the cards never reach the middle of the screen.
     */
    fun visible(): List<Entry> = entries.take(visibleCount())

    fun hiddenCount(): Int = entries.size - visibleCount()

    private fun visibleCount(): Int {
        val pending = entries.count { it.card.rank != NotificationRank.PASSING }
        val news = (entries.size - pending).coerceAtMost(if (pending == 0) newsLimit else 1)
        return (pending + news).coerceAtMost(maxVisible)
    }

    fun find(key: String): Entry? = entries.firstOrNull { it.card.key == key }

    fun show(card: NotificationCard) {
        val old = find(card.key)
        // An ongoing card that only changes keeps its place. News goes to the top again
        if (old != null && old.card.rank == card.rank && card.rank != NotificationRank.PASSING) {
            old.card = card
            old.ageMs = 0
            return
        }
        entries.remove(old)
        entries += Entry(card, nextOrder++)
        entries.sortWith(DISPLAY_ORDER)
    }

    fun remove(key: String): Boolean = entries.removeIf { it.card.key == key }

    fun clear() = entries.clear()

    /**
     * Lets [elapsedMs] pass and drops the cards whose time is over.
     *
     * @param paused cards the player is looking at or can't see, which wait. Deadlines never do
     */
    fun advance(elapsedMs: Long, paused: (Entry) -> Boolean = { false }) {
        val visible = visibleCount()
        entries.forEachIndexed { index, entry ->
            if (entry.card.countdown || (index < visible && !paused(entry))) entry.ageMs += elapsedMs
        }
        entries.removeIf { entry -> entry.leftMs == 0L }
    }

    companion object {
        const val MAX_VISIBLE = 3
        const val MAX_NEWS = 2

        private val DISPLAY_ORDER = compareBy<Entry>(
            { it.card.rank },
            { if (it.card.rank == NotificationRank.PASSING) -it.order else it.order }
        )
    }
}
