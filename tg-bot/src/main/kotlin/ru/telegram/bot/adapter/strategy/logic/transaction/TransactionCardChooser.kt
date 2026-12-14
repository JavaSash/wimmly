package ru.telegram.bot.adapter.strategy.logic.transaction

import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.SearchPageAction
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.SearchDeleteState
import ru.telegram.bot.adapter.dto.SearchDeleteStateCodec
import ru.telegram.bot.adapter.dto.SearchSelection
import ru.telegram.bot.adapter.dto.TransactionCardAction
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.service.EditTransactionDraftService
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.service.TransactionService
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser
import ru.telegram.bot.adapter.strategy.logic.common.hasInlineButton
import ru.telegram.bot.adapter.utils.SearchPageCallbackCodec

@Component
class TransactionCardChooser(
    private val contextRepository: ChatContextRepository,
    private val searchRepository: SearchContextRepository,
    private val transactionService: TransactionService,
    private val editDraftService: EditTransactionDraftService,
    private val errorService: ErrorService
) : CallbackChooser {
    override val callbackPrefix = TransactionCardAction.CALLBACK_PREFIX
        // TODO посмотреть подробнее логику, упростить читаемость
    override fun executeGuarded(chatId: Long, callbackQuery: CallbackQuery, pending: String): ExecuteStatus {
        val callback = SearchPageCallbackCodec.parse(callbackQuery.data) ?: return ExecuteStatus.NOTHING
        if (!callbackQuery.hasInlineButton()) return ExecuteStatus.NOTHING
        val context = contextRepository.getUser(chatId) ?: return ExecuteStatus.NOTHING
        val selection = SearchSelection.decode(context.flowContext)
        // Cards sent before V5 stored the selection only in the verified Telegram button.
        if (selection == null && context.flowContext != StepCode.MANAGE_TRANSACTIONS.name) return ExecuteStatus.NOTHING
        if (selection != null && selection.page != callback.page) return ExecuteStatus.NOTHING
        if (callback.action == SearchPageAction.RETURN) {
            val flow = SearchSelection(callback.page).encode()
            return if (contextRepository.updateReservedFlow(chatId, StepCode.TRANSACTION_CARD, pending, flow)) {
                ExecuteStatus.BACK
            } else ExecuteStatus.NOTHING
        }
        if (selection != null && callback.displayId != selection.displayId) return ExecuteStatus.NOTHING
        val displayId = callback.displayId ?: return ExecuteStatus.NOTHING
        val transaction = ownedTransaction(chatId, displayId)
        val prepared = when (callback.action) {
            SearchPageAction.EDIT -> editDraftService.initialize(
                chatId = chatId, transaction = transaction, page = callback.page, pending = pending
            )
            SearchPageAction.DELETE -> {
                val flow = SearchDeleteStateCodec.encode(SearchDeleteState(callback.page, displayId))
                contextRepository.updateReservedFlow(chatId, StepCode.TRANSACTION_CARD, pending, flow)
            }
            else -> false
        }
        return if (prepared) ExecuteStatus.FINAL else ExecuteStatus.NOTHING
    }

    override fun execute(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus {
        if (chatId <= 0 || callbackQuery.message?.chatId != chatId || callbackQuery.from?.id != chatId) return ExecuteStatus.NOTHING
        if (!callbackQuery.hasInlineButton() || callbackQuery.data?.startsWith(callbackPrefix) != true) return ExecuteStatus.NOTHING
        val parts = callbackQuery.data.orEmpty().removePrefix(callbackPrefix).split(':')
        val action = TransactionCardAction.entries.firstOrNull { it.name == parts.firstOrNull() }
        val displayId = parts.getOrNull(1)?.toLongOrNull()
        if (parts.size != 2 || action == null || displayId == null || displayId <= 0) return ExecuteStatus.NOTHING
        if (!contextRepository.claimIdleDialog(chatId)) return ExecuteStatus.NOTHING
        try {
            val transaction = ownedTransaction(chatId, displayId)
            when (action) {
                TransactionCardAction.EDIT -> editDraftService.initialize(chatId, transaction)
                TransactionCardAction.DELETE -> {
                    searchRepository.updateTrxId(chatId, transaction.displayId)
                    contextRepository.updateFlowContext(chatId, StepCode.DELETE_TRANSACTION.name)
                    contextRepository.updateAccept(chatId, false)
                }
            }
        } catch (error: Exception) {
            errorService.logError(
                chatId = chatId,
                exc = if (error is ValidationException) error else ValidationException("Не удалось загрузить транзакцию. Повторите действие через карточку или меню"),
                data = displayId.toString(),
                errorStep = StepCode.MENU
            )
        }
        return ExecuteStatus.FINAL
    }

    private fun ownedTransaction(chatId: Long, displayId: Long) =
        transactionService.getUserTransactionByDisplayId(chatId, displayId)
            ?.takeIf { it.userId == chatId.toString() && it.displayId == displayId }
            ?: throw ValidationException("Транзакция больше недоступна")
}
