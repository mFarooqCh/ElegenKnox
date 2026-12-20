package com.elegen.elegencashbook.data.sync

/** One Entry row a pull applied, reduced to what Group Activity detection needs. */
data class PulledEntry(
    val bookId: String,
    val createdByUid: String,
    /** True when this phone already had the row before the pull, i.e. an edit, not a new Entry. */
    val existedLocally: Boolean,
    val isDeleted: Boolean,
)

data class BookActivity(val bookId: String, val newEntryCount: Int)

/**
 * New Entries by other people, grouped per Book (ADR 0001). The first transaction pull after
 * login/install hydrates the whole history, so it must stay silent or it would flood old entries.
 */
fun detectGroupActivity(pulled: List<PulledEntry>, myUid: String, firstPull: Boolean): List<BookActivity> {
    if (firstPull) return emptyList()
    return pulled
        .filter { !it.existedLocally && !it.isDeleted && it.createdByUid != myUid }
        .groupingBy { it.bookId }
        .eachCount()
        .map { (bookId, count) -> BookActivity(bookId, count) }
}
