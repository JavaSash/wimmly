package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.SearchTransition
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.strategy.stepper.common.SearchStep

@Component
internal class EditTransactionStep : SearchStep {

    override fun getNextStep(action: SearchTransition): StepCode? =
        StepCode.SEARCH_RESULTS.takeIf { action == SearchTransition.RETURN_FROM_EDIT }
}
