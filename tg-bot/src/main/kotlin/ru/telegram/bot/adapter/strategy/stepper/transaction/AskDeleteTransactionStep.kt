package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.service.DeleteTransactionContextService
import ru.telegram.bot.adapter.strategy.stepper.common.Step

@Component
internal class AskDeleteTransactionStep(
    private val chatContextRepository: ChatContextRepository,
    private val deleteContext: DeleteTransactionContextService
) : Step {
    override fun getNextStep(chatId: Long): StepCode? =
        when (chatContextRepository.getUser(chatId)?.accept) {
            true -> StepCode.REMOVE_TRANSACTION
            false -> deleteContext.finish(chatId, confirmed = false)?.let { StepCode.TRANSACTION_CARD }
            null -> null
        }
}