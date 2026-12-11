package ru.telegram.bot.adapter.strategy.data.transaction

import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Repository
import ru.telegram.bot.adapter.dto.budget.TransactionSearchRq
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.service.TransactionService
import ru.telegram.bot.adapter.strategy.data.common.PagedRepository
import ru.telegram.bot.adapter.strategy.dto.SearchResultsDto

@Repository
class SearchResultsRepository(
    private val transactionService: TransactionService,
    private val searchContextRepository: SearchContextRepository,
    private val showTransactionsRepository: ShowTransactionsRepository
) : PagedRepository<SearchResultsDto>() {

    override fun getPage(chatId: Long, page: Int): SearchResultsDto {
        val filters = checkNotNull(searchContextRepository.findById(chatId))
        val result = transactionService.getTransactionPage(
            filters = TransactionSearchRq(
                type = filters.type,
                userId = chatId.toString(),
                category = filters.category,
                from = filters.dateFrom,
                toExclusive = filters.dateTo,
                displayId = null,
                limit = 7
            ),
            pageable = PageRequest.of(page, 7)
        )
        return SearchResultsDto(showTransactionsRepository.toItems(result.items), page, result.hasNext)
    }
}
