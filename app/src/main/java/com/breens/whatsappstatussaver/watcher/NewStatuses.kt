package com.breens.whatsappstatussaver.watcher

/**
 * Spots statuses that appeared since the last check (spec 2.7 R1). Opening a status in WhatsApp
 * writes its file into `.Statuses`, so a file we haven't seen before is a status just viewed.
 *
 * The snapshot is the set of keys from the last check. Statuses expire after 24 hours, so it
 * stays small and needs no pruning: each check replaces it with what's in the folders now.
 */
object NewStatuses {

    /** Items in [current] whose key isn't in [snapshot], keeping [current]'s order. */
    fun <T> find(snapshot: Set<String>, current: List<T>, key: (T) -> String): List<T> =
        current.filter { key(it) !in snapshot }

    /** The snapshot to store after a check that saw [current]. */
    fun <T> snapshotOf(current: List<T>, key: (T) -> String): Set<String> = current.mapTo(mutableSetOf(), key)
}
