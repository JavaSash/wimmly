package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.strategy.stepper.common.Step

@Component
class TransactionCardStep(
    private val contextRepository: ChatContextRepository,
    private val errorService: ErrorService
) : Step {
    override fun getNextStep(chatId: Long): StepCode {
        val flow = contextRepository.getUser(chatId)?.flowContext
        val next = if (flow == StepCode.DELETE_TRANSACTION.name) StepCode.SHOW_TRANSACTIONS else StepCode.EDIT_TRANSACTION
        return errorService.resolveNextStep(chatId, next)
    }
}
