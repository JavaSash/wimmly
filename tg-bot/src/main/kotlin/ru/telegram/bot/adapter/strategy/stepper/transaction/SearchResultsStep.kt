package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.SearchTransition
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.strategy.stepper.common.SearchStep

@Component
internal class SearchResultsStep : SearchStep {

    override fun getNextStep(action: SearchTransition): StepCode? = when (action) {
        SearchTransition.PAGE -> StepCode.SEARCH_RESULTS
        SearchTransition.OPEN_CARD -> StepCode.SEARCH_RESULT_CARD
        else -> null
    }
}
