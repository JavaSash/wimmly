package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.service.DeleteTransactionContextService
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.service.TransactionService
import ru.telegram.bot.adapter.strategy.stepper.common.Step

@Component
class RemoveTransactionStep(
    private val deleteContext: DeleteTransactionContextService,
    private val transactionService: TransactionService,
    private val errorService: ErrorService
) : Step {
    override fun getNextStep(chatId: Long): StepCode? {
        try {
            val displayId = deleteContext.finish(chatId, confirmed = true) ?: return null
            // todo выполнение логики ответственность чузера, степ класс просто определяет следующий шаг
            transactionService.removeTransaction(chatId, displayId)
        } catch (error: Exception) {
            errorService.logError(
                chatId = chatId,
                exc = ValidationException("Удаление не подтверждено. Повторите действие через карточку или меню"),
                data = error.javaClass.simpleName,
                errorStep = StepCode.MENU
            )
        }
        return errorService.resolveNextStep(chatId = chatId, onSuccessStep = StepCode.TRANSACTION_REMOVED)
    }
}
