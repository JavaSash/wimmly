package ru.telegram.bot.adapter.service

import mu.KLogging
import org.springframework.stereotype.Service
import ru.telegram.bot.adapter.dto.SearchDeleteState
import ru.telegram.bot.adapter.dto.SearchDeleteStateCodec
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.data.transaction.ShowTransactionsRepository
import ru.telegram.bot.adapter.strategy.dto.SearchResultCardDto

@Service
class SearchCardDeletionService(
    private val contextRepository: ChatContextRepository,
    private val transactions: ShowTransactionsRepository,
    private val transactionService: TransactionService
) {
    companion object : KLogging()

    internal fun prepareConfirmation(chatId: Long, page: Int, displayId: Long): String {
        if (transactions.findOwnedTransaction(chatId, displayId) == null) {
            throw ValidationException("Транзакция недоступна")
        }
        return SearchDeleteStateCodec.encode(SearchDeleteState(page, displayId))
    }

    internal fun prepareReturn(chatId: Long, pending: String, confirmed: Boolean): SearchDeleteReturn? {
        val context = contextRepository.getUser(chatId) ?: return null
        if (context.stepCode != StepCode.ASK_DELETE_TRANSACTION.name || context.text != pending) return null

        val state = SearchDeleteStateCodec.decode(context.flowContext) ?: return null
        val displayId = state.displayId ?: return SearchDeleteReturn(state.page, card = null)
        val transaction = transactions.findOwnedTransaction(chatId, displayId)
        if (transaction != null && !confirmed) return SearchDeleteReturn(state.page, SearchResultCardDto(transaction, state.page))

        if (transaction != null) {
            try {
                transactionService.removeTransaction(chatId, displayId)
            } catch (error: Exception) {
                logger.warn(error) { "Удаление транзакции $displayId не подтверждено для чата $chatId" }
                throw ValidationException("Удаление не подтверждено. Повторите попытку или отмените действие.")
            }
        }

        // A retry after a confirmed deletion only reloads the search page.
        val returnState = SearchDeleteStateCodec.encode(SearchDeleteState(state.page, displayId = null))
        if (!contextRepository.updateReservedFlow(chatId, StepCode.ASK_DELETE_TRANSACTION, pending, returnState)) return null
        return SearchDeleteReturn(state.page, card = null)
    }
}

internal data class SearchDeleteReturn(val page: Int, val card: SearchResultCardDto?)
