package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.strategy.stepper.common.Step

@Component
class SearchTransactionsStep : Step {

    override fun getNextStep(chatId: Long): StepCode? {
        return null // The selected filter determines the next step in SearchTransactionsChooser.
    }
}