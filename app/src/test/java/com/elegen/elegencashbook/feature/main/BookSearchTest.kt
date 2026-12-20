package com.elegen.elegencashbook.feature.main

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BookSearchTest {

    private fun book(name: String) = BookItem(
        id = name, name = name, metaText = "", balanceText = "", balanceIsNegative = false, entryCount = 0,
    )

    private val books = listOf(book("Yyy"), book("Cash Books 📚"), book("Project Book"))

    private fun names(query: String) = filterBooksByName(books, query).map { it.name }

    @Test
    fun `blank query returns every book in order`() {
        assertEquals(listOf("Yyy", "Cash Books 📚", "Project Book"), names(""))
        assertEquals(listOf("Yyy", "Cash Books 📚", "Project Book"), names("   "))
    }

    @Test
    fun `match ignores case`() {
        assertEquals(listOf("Project Book"), names("PROJECT"))
    }

    @Test
    fun `match is a substring anywhere in the name, keeping list order`() {
        assertEquals(listOf("Cash Books 📚", "Project Book"), names("book"))
        assertEquals(listOf("Project Book"), names("ject b"))
    }

    @Test
    fun `surrounding whitespace in the query is ignored`() {
        assertEquals(listOf("Yyy"), names("  yyy "))
    }

    @Test
    fun `no match returns empty`() {
        assertEquals(emptyList<String>(), names("zzz"))
    }
}
