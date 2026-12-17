package ru.telegram.bot.adapter.strategy.data.transaction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.whenever
import org.springframework.data.domain.Pageable
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.SearchSelection
import ru.telegram.bot.adapter.dto.budget.TransactionSearchPage
import ru.telegram.bot.adapter.dto.budget.TransactionSearchRq
import ru.telegram.bot.adapter.formChatContext
import ru.telegram.bot.adapter.formSearchContext
import ru.telegram.bot.adapter.formTransactionRs
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.service.TransactionService
import ru.telegram.bot.adapter.utils.Constants.Transaction.UNKNOWN_CATEGORY

@ExtendWith(MockitoExtension::class)
class SearchResultsRepositoryTest {
    @Mock lateinit var contexts: ChatContextRepository
    @Mock lateinit var search: SearchContextRepository
    @Mock lateinit var transactions: TransactionService
    @Mock lateinit var categories: SelectCategoryRepository

    @Test
    fun `empty last page falls back and retains records with an unknown category`() {
        val record = formTransactionRs(category = "archived")
        val filters = formSearchContext().apply {
            dateFrom = record.createdAt.minusSeconds(60)
            dateTo = record.createdAt.plusSeconds(60)
        }
        val request = TransactionSearchRq(
            type = filters.type, userId = CHAT_ID.toString(), category = filters.category, limit = 7,
            displayId = null, from = filters.dateFrom, toExclusive = filters.dateTo
        )
        val size = Pageable.ofSize(request.limit)
        whenever(contexts.getUser(CHAT_ID)).thenReturn(formChatContext(SearchSelection(2).encode()))
        whenever(search.findById(CHAT_ID)).thenReturn(filters)
        whenever(transactions.getTransactionPage(request, size.withPage(2))).thenReturn(TransactionSearchPage(emptyList(), false))
        whenever(transactions.getTransactionPage(request, size.withPage(1))).thenReturn(TransactionSearchPage(listOf(record), false))
        whenever(categories.getCategoryNames(record.type)).thenReturn(emptyMap())
        val repository = SearchResultsRepository(contexts, transactions, search, ShowTransactionsRepository(transactions, categories))

        val result = repository.getData(CHAT_ID)

        assertAll(
            { assertEquals(1, result.page) },
            { assertFalse(result.hasNext) },
            { assertEquals(listOf(record.displayId), result.transactions.map { it.displayId }) },
            { assertEquals(listOf(UNKNOWN_CATEGORY), result.transactions.map { it.category }) }
        )
        inOrder(transactions) {
            verify(transactions).getTransactionPage(request, size.withPage(2))
            verify(transactions).getTransactionPage(request, size.withPage(1))
        }
    }
}
