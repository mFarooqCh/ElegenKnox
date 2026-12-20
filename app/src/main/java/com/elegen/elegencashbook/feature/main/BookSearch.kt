package com.elegen.elegencashbook.feature.main

fun filterBooksByName(books: List<BookItem>, query: String): List<BookItem> {
    val q = query.trim()
    if (q.isEmpty()) return books
    return books.filter { it.name.contains(q, ignoreCase = true) }
}
