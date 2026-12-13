package ru.telegram.bot.adapter.strategy.data.transaction

import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Repository
import ru.telegram.bot.adapter.dto.budget.TransactionSearchRq
import ru.telegram.bot.adapter.dto.EditTransactionState
import ru.telegram.bot.adapter.dto.SearchDeleteStateCodec
import ru.telegram.bot.adapter.dto.SearchSelection
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.service.TransactionService
import ru.telegram.bot.adapter.strategy.data.common.PagedRepository
import ru.telegram.bot.adapter.strategy.dto.SearchResultsDto

@Repository
class SearchResultsRepository(
    private val contextRepository: ChatContextRepository,
    private val transactionService: TransactionService,
    private val searchContextRepository: SearchContextRepository,
    private val showTransactionsRepository: ShowTransactionsRepository
) : PagedRepository<SearchResultsDto>() {

    override fun getData(chatId: Long): SearchResultsDto {
        val flow = contextRepository.getUser(chatId)?.flowContext
        val page = SearchSelection.decode(flow)?.page
            ?: SearchDeleteStateCodec.decode(flow)?.page
            ?: EditTransactionState.decode(flow.orEmpty()).searchPage
        return getPage(chatId, checkNotNull(page))
    }

    override fun getPage(chatId: Long, page: Int): SearchResultsDto {
        val filters = checkNotNull(searchContextRepository.findById(chatId))
        val request = TransactionSearchRq(
            type = filters.type,
            userId = chatId.toString(),
            category = filters.category,
            from = filters.dateFrom,
            toExclusive = filters.dateTo,
            displayId = null,
            limit = 7
        )

        var currentPage = page
        while (true) {
            val result = transactionService.getTransactionPage(request, Pageable.ofSize(request.limit).withPage(currentPage))
            if (result.items.isNotEmpty() || currentPage == 0) {
                return SearchResultsDto(showTransactionsRepository.toItems(result.items), currentPage, result.hasNext)
            }
            currentPage--
        }
    }
}
