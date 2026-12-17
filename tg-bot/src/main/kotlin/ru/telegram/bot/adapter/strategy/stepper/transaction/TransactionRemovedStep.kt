package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.ExpectedScreen
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.stepper.common.Step

@Component
class TransactionRemovedStep(private val contextRepository: ChatContextRepository) : Step {
    override fun getNextStep(chatId: Long): StepCode? {
        val context = contextRepository.getUser(chatId) ?: return null
        if (context.prevStep != StepCode.SEARCH_RESULTS.name) return StepCode.MENU
        val screen = ExpectedScreen(StepCode.TRANSACTION_REMOVED, context.text ?: return null)
        // todo степ класс не должен менять prev_step, должен только выдавать следующий или предыдущи шаг (при необходимости флоу)
        return if (contextRepository.updatePrevStep(chatId = chatId, prevStep = null, expectedScreen = screen)) {
            StepCode.SEARCH_RESULTS
        } else null
    }
}
