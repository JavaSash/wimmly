package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.strategy.stepper.common.Step

@Component
class EnterSearchPeriodStep(
    private val searchContextRepository: SearchContextRepository,
    private val errorService: ErrorService
) : Step {

    override fun getNextStep(chatId: Long): StepCode {
        val nextStep = if (searchContextRepository.findById(chatId)?.dateTo == null) {
            StepCode.ENTER_SEARCH_PERIOD
        } else StepCode.SEARCH_TRANSACTIONS

        return errorService.resolveNextStep(chatId, nextStep)
    }
}
