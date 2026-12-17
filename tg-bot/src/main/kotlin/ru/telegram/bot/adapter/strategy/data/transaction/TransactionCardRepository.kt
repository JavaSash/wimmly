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
        // todo заменить везде checkNotNull на выброс кастомных исключений
        val context = checkNotNull(contextRepository.getUser(chatId))
        val selection = checkNotNull(SearchSelection.decode(context.flowContext))
        val transaction = transactions.findOwnedTransaction(chatId, checkNotNull(selection.displayId))
            ?: throw ValidationException("Транзакция недоступна")
        return SearchResultCardDto(transaction = transaction, page = selection.page, from = context.prevStep)
    }
}
