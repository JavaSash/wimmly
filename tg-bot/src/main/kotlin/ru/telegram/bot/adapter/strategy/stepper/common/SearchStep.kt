package ru.telegram.bot.adapter.strategy.stepper.common

import ru.telegram.bot.adapter.dto.enums.SearchTransition
import ru.telegram.bot.adapter.dto.enums.StepCode

internal interface SearchStep : Step {
    override fun getNextStep(chatId: Long): StepCode? = null

    fun getNextStep(action: SearchTransition): StepCode?
}
