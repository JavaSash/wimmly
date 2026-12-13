package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.EditTransactionState
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.SearchDeleteStateCodec
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.strategy.stepper.common.NavigableStep

@Component
class TransactionCardStep(
    private val contextRepository: ChatContextRepository,
    private val errorService: ErrorService
) : NavigableStep {
    // TODO Проверить отсутствие следующего шага для неполного состояния карточки на ревью релиза.
    override fun getNextStep(chatId: Long): StepCode? {
        val context = contextRepository.getUser(chatId) ?: return null
        val flow = context.flowContext
        val next = when {
            flow == StepCode.DELETE_TRANSACTION.name -> StepCode.SHOW_TRANSACTIONS
            SearchDeleteStateCodec.decode(flow)?.displayId != null -> StepCode.ASK_DELETE_TRANSACTION
            EditTransactionState.decode(flow.orEmpty()).transactionId != null -> StepCode.EDIT_TRANSACTION
            else -> null
        }
        return errorService.resolveNextStep(context, next)
    }

    override fun getPrevStep(chatId: Long): StepCode =
        if (contextRepository.getUser(chatId)?.prevStep == StepCode.SEARCH_RESULTS.name) StepCode.SEARCH_RESULTS
        else StepCode.MENU
}
