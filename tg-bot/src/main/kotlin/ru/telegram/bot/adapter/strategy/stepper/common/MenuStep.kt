package ru.telegram.bot.adapter.strategy.stepper.common

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.StepCode

@Component
class MenuStep(private val finalStep: FinalStep) : Step {
    override fun getNextStep(chatId: Long): StepCode {
        finalStep.clearDialogState(chatId)
        return StepCode.MAIN_MENU
    }
}
