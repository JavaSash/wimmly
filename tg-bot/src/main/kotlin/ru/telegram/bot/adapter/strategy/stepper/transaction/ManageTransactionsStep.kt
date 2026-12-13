package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.SearchFilterAction
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.SearchSelection
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.stepper.common.Step

@Component
internal class ManageTransactionsStep(private val contextRepository: ChatContextRepository) : Step {
    // TODO формат flowContext должен быть единообразным и храниться в одном месте\енаме
    override fun getNextStep(chatId: Long): StepCode? =
        when (val flow = contextRepository.getUser(chatId)?.flowContext) {
            SearchFilterAction.PERIOD.callbackData -> StepCode.ENTER_SEARCH_PERIOD
            StepCode.MANAGE_TRANSACTIONS.name -> StepCode.ASK_TRANSACTION_TYPE
            SearchFilterAction.RESET_CATEGORY.callbackData, SearchFilterAction.RESET_PERIOD.callbackData -> StepCode.MANAGE_TRANSACTIONS
            else -> SearchSelection.decode(flow)?.let { StepCode.SEARCH_RESULTS }
        }
}
