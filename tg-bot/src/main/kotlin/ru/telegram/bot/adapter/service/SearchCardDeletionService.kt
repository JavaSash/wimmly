package ru.telegram.bot.adapter.service

import mu.KLogging
import org.springframework.stereotype.Service
import ru.telegram.bot.adapter.dto.SearchDeleteState
import ru.telegram.bot.adapter.dto.SearchDeleteStateCodec
import ru.telegram.bot.adapter.dto.SearchSelection
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.data.transaction.ShowTransactionsRepository

@Service
class SearchCardDeletionService(
    private val contextRepository: ChatContextRepository,
    private val transactions: ShowTransactionsRepository,
    private val transactionService: TransactionService
) {
    companion object : KLogging()
    // TODO переусложнил логику, сложно читать
    internal fun process(chatId: Long, pending: String, confirmed: Boolean): ExecuteStatus {
        val context = contextRepository.getUser(chatId) ?: return ExecuteStatus.NOTHING
        val step = StepCode.ASK_DELETE_TRANSACTION
        if (context.stepCode != step.name || context.text != pending) return ExecuteStatus.NOTHING
        if (context.prevStep != null && context.prevStep != StepCode.SEARCH_RESULTS.name) return ExecuteStatus.NOTHING
        val state = SearchDeleteStateCodec.decode(context.flowContext) ?: return ExecuteStatus.NOTHING
        val displayId = state.displayId ?: return ExecuteStatus.FINAL
        val transaction = transactions.findOwnedTransaction(chatId, displayId)
        if (transaction != null && !confirmed) {
            val selection = SearchSelection(state.page, displayId)
            if (!contextRepository.updateReservedFlow(chatId, step, pending, selection.encode())) return ExecuteStatus.NOTHING
            return ExecuteStatus.BACK
        }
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
        return if (contextRepository.updateReservedFlow(chatId, step, pending, returnState)) ExecuteStatus.FINAL
        else ExecuteStatus.NOTHING
    }
}
