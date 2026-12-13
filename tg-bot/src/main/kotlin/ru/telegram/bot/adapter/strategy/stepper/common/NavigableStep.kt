package ru.telegram.bot.adapter.strategy.stepper.common

import ru.telegram.bot.adapter.dto.enums.StepCode

interface NavigableStep : Step {
    fun getPrevStep(chatId: Long): StepCode?
}
