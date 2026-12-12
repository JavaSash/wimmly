package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.SearchTransition
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.stepper.common.SearchStep

@Component
internal class AskDeleteTransactionStep(
    private val chatContextRepository: ChatContextRepository
) : SearchStep {
    override fun getNextStep(action: SearchTransition): StepCode? = when (action) {
        SearchTransition.CANCEL_DELETE -> StepCode.SEARCH_RESULT_CARD
        SearchTransition.RETURN_FROM_DELETE -> StepCode.SEARCH_RESULTS
        else -> null
    }

    override fun getNextStep(chatId: Long): StepCode? {
        val user = chatContextRepository.getUser(chatId)
        return when (user?.accept) {
            true -> StepCode.REMOVE_TRANSACTION
            false -> StepCode.MENU
            else -> null // todo ERROR step?
        }
    }
}