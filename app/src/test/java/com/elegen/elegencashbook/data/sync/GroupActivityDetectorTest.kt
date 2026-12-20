package com.elegen.elegencashbook.data.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GroupActivityDetectorTest {

    private val me = "me-uid"

    private fun entry(
        bookId: String,
        by: String = "ali-uid",
        existedLocally: Boolean = false,
        deleted: Boolean = false,
    ) = PulledEntry(bookId = bookId, createdByUid = by, existedLocally = existedLocally, isDeleted = deleted)

    @Test
    fun `new entry by someone else is reported`() {
        assertEquals(listOf(BookActivity("b1", 1)), detectGroupActivity(listOf(entry("b1")), me, firstPull = false))
    }

    @Test
    fun `my own new entry is not reported, even from another device`() {
        assertEquals(emptyList<BookActivity>(), detectGroupActivity(listOf(entry("b1", by = me)), me, firstPull = false))
    }

    @Test
    fun `edits to entries already on this phone are not reported`() {
        assertEquals(emptyList<BookActivity>(), detectGroupActivity(listOf(entry("b1", existedLocally = true)), me, firstPull = false))
    }

    @Test
    fun `deleted entries are not reported`() {
        assertEquals(emptyList<BookActivity>(), detectGroupActivity(listOf(entry("b1", deleted = true)), me, firstPull = false))
    }

    @Test
    fun `first pull after login or install never reports`() {
        assertEquals(emptyList<BookActivity>(), detectGroupActivity(listOf(entry("b1"), entry("b2")), me, firstPull = true))
    }

    @Test
    fun `entries are grouped per book in first-seen order`() {
        val pulled = listOf(entry("b2"), entry("b1"), entry("b2", by = "sara-uid"), entry("b1", by = me), entry("b2"))
        assertEquals(
            listOf(BookActivity("b2", 3), BookActivity("b1", 1)),
            detectGroupActivity(pulled, me, firstPull = false),
        )
    }
}
