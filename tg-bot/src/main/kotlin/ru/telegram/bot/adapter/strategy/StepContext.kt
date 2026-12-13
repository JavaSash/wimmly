package ru.telegram.bot.adapter.strategy

import mu.KLogging
import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.strategy.stepper.common.NavigableStep
import ru.telegram.bot.adapter.strategy.stepper.common.Step

/**
 * Choose step
  */
@Component
class StepContext(private val step: List<Step>) {

    companion object:KLogging()

    fun prev(chatId: Long, stepCode: StepCode): StepCode? =
        step.filterIsInstance<NavigableStep>()
            .firstOrNull { it.isAvailableForCurrentStep(stepCode) }
            ?.getPrevStep(chatId)

    fun next(chatId: Long, stepCode: StepCode): StepCode? {
        logger.info { "$$$ StepContext.next step $stepCode for chat $chatId" }
        return step.firstOrNull { it.isAvailableForCurrentStep(stepCode) }?.getNextStep(chatId)
    }

}
