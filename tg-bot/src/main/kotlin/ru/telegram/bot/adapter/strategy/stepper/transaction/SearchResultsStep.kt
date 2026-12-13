package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.SearchPageAction
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.SearchSelection
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.stepper.common.NavigableStep

@Component
internal class SearchResultsStep(private val contextRepository: ChatContextRepository) : NavigableStep {
    override fun getNextStep(chatId: Long): StepCode? {
        val flow = contextRepository.getUser(chatId)?.flowContext
        if (flow == SearchPageAction.MENU.name) return StepCode.MENU
        val selection = SearchSelection.decode(flow) ?: return null
        return if (selection.displayId == null) StepCode.SEARCH_RESULTS else StepCode.TRANSACTION_CARD
    }

    override fun getPrevStep(chatId: Long): StepCode = StepCode.MANAGE_TRANSACTIONS
}
