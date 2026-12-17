package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.stepper.common.Step

@Component
class TransactionRemovedStep(private val contextRepository: ChatContextRepository) : Step {
    override fun getNextStep(chatId: Long): StepCode =
        if (contextRepository.getUser(chatId)?.prevStep == StepCode.SEARCH_RESULTS.name) StepCode.SEARCH_RESULTS
        else StepCode.MENU
}
