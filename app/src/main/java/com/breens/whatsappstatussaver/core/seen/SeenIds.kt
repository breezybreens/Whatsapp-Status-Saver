package com.breens.whatsappstatussaver.core.seen

/**
 * Statuses the user has opened in our app, so the grid can show a NEW badge on the rest
 * (spec 2.1 R3). Stored in DataStore as a string set of `<seenAtMillis>|<id>` entries.
 * Entries older than [MAX_AGE_MS] are dropped: statuses expire after 24 hours anyway.
 */
object SeenIds {
    const val MAX_AGE_MS = 48L * 60 * 60 * 1000

    /** The ids in [entries] that are still fresh at [now]. */
    fun decode(entries: Set<String>, now: Long): Set<String> =
        entries.mapNotNullTo(mutableSetOf()) { entry -> parse(entry)?.takeIf { now - it.first < MAX_AGE_MS }?.second }

    /** [entries] plus [ids] seen at [now], without duplicates or stale entries. */
    fun add(entries: Set<String>, ids: Collection<String>, now: Long): Set<String> {
        val kept = entries.mapNotNull(::parse)
            .filter { (seenAt, id) -> now - seenAt < MAX_AGE_MS && id !in ids }
            .map { (seenAt, id) -> encode(seenAt, id) }
        return (kept + ids.map { encode(now, it) }).toSet()
    }

    private fun encode(seenAt: Long, id: String) = "$seenAt|$id"

    private fun parse(entry: String): Pair<Long, String>? {
        val separator = entry.indexOf('|')
        if (separator <= 0) return null
        val seenAt = entry.substring(0, separator).toLongOrNull() ?: return null
        return seenAt to entry.substring(separator + 1)
    }
}
