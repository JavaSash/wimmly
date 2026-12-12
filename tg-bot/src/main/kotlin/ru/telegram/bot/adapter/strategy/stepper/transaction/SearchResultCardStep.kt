package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.SearchTransition
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.strategy.stepper.common.SearchStep

@Component
internal class SearchResultCardStep : SearchStep {

    override fun getNextStep(action: SearchTransition): StepCode? = when (action) {
        SearchTransition.RETURN_FROM_CARD -> StepCode.SEARCH_RESULTS
        SearchTransition.EDIT_CARD -> StepCode.EDIT_TRANSACTION
        SearchTransition.DELETE_CARD -> StepCode.ASK_DELETE_TRANSACTION
        else -> null
    }
}
