package io.novelia.app.domain.gateway

import io.novelia.app.data.entities.Book
import io.novelia.app.domain.model.BookDictionary
import io.novelia.app.domain.model.DictPair

interface DictionaryGateway {
    fun getBookDictionaries(book: Book): BookDictionary
    fun updateBookDic(book: Book, newPairs: List<DictPair>)
    fun clearBookDictionary(book: Book)
}

