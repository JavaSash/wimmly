package ru.telegram.bot.adapter.strategy

import mu.KLogging
import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.SearchTransition
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.strategy.stepper.common.SearchStep
import ru.telegram.bot.adapter.strategy.stepper.common.Step

/**
 * Choose next step
  */
@Component
class StepContext(private val step: List<Step>) {

    companion object:KLogging()

    internal fun next(stepCode: StepCode, action: SearchTransition): StepCode? =
        step.filterIsInstance<SearchStep>()
            .firstOrNull { it.isAvailableForCurrentStep(stepCode) }
            ?.getNextStep(action)

    fun next(chatId: Long, stepCode: StepCode): StepCode? {
        logger.info { "$$$ StepContext.next step $stepCode for chat $chatId" }
        return step.firstOrNull { it.isAvailableForCurrentStep(stepCode) }?.getNextStep(chatId)
    }

}
