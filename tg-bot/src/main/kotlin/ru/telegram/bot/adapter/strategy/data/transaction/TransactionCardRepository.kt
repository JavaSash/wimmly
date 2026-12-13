package ru.telegram.bot.adapter.strategy.data.transaction

import org.springframework.stereotype.Repository
import ru.telegram.bot.adapter.dto.SearchSelection
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.data.common.AbstractRepository
import ru.telegram.bot.adapter.strategy.dto.SearchResultCardDto

@Repository
class TransactionCardRepository(
    private val contextRepository: ChatContextRepository,
    private val transactions: ShowTransactionsRepository
) : AbstractRepository<SearchResultCardDto>() {
    override fun getData(chatId: Long): SearchResultCardDto {
        val selection = checkNotNull(SearchSelection.decode(contextRepository.getUser(chatId)?.flowContext))
        val transaction = transactions.findOwnedTransaction(chatId, checkNotNull(selection.displayId))
            ?: throw ValidationException("Транзакция недоступна")
        return SearchResultCardDto(transaction, selection.page)
    }
}
