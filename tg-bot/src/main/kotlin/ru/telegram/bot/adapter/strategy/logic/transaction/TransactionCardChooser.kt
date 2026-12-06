package ru.telegram.bot.adapter.strategy.logic.transaction

import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.dto.TransactionCardAction
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.service.EditTransactionDraftService
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.service.TransactionService
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser

@Component
class TransactionCardChooser(
    private val contextRepository: ChatContextRepository,
    private val searchRepository: SearchContextRepository,
    private val transactionService: TransactionService,
    private val editDraftService: EditTransactionDraftService,
    private val errorService: ErrorService
) : CallbackChooser {
    override val callbackPrefix = TransactionCardAction.CALLBACK_PREFIX

    override fun execute(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus {
        val source = callbackQuery.message as? Message ?: return ExecuteStatus.NOTHING
        if (chatId <= 0 || source.chatId != chatId || callbackQuery.from.id != chatId) return ExecuteStatus.NOTHING
        val buttons = source.replyMarkup?.keyboard ?: return ExecuteStatus.NOTHING
        if (buttons.flatten().none { it.callbackData == callbackQuery.data }) return ExecuteStatus.NOTHING
        val parts = callbackQuery.data.orEmpty().removePrefix(callbackPrefix).split(':')
        val action = TransactionCardAction.entries.firstOrNull { it.name == parts.firstOrNull() }
        val displayId = parts.getOrNull(1)?.toLongOrNull()
        if (parts.size != 2 || action == null || displayId == null || displayId <= 0) return ExecuteStatus.NOTHING
        if (!contextRepository.claimIdleDialog(chatId)) return ExecuteStatus.NOTHING
        try {
            val transaction = transactionService.getUserTransactionByDisplayId(chatId, displayId)
            if (transaction == null || transaction.userId != chatId.toString()) {
                throw ValidationException("Транзакция больше недоступна")
            }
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
}
