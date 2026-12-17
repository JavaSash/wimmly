package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.strategy.stepper.common.Step

@Component
class ShowTransactionsStep : Step {
    // todo после показа транзакций разве финальный шаг идёт?
    override fun getNextStep(chatId: Long): StepCode = StepCode.FINAL
}