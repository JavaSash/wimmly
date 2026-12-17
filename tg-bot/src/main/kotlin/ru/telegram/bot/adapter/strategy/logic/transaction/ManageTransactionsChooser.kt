package ru.telegram.bot.adapter.strategy.logic.transaction

import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import ru.telegram.bot.adapter.dto.ExpectedScreen
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.SearchFilterAction
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.SearchSelection
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser

@Component
class ManageTransactionsChooser(
    private val contextRepository: ChatContextRepository,
    private val searchContextRepository: SearchContextRepository
) : CallbackChooser {
    // TODO На ревью релиза проверить необходимость отдельного executeGuarded для фильтров.
    override fun executeGuarded(chatId: Long, callbackQuery: CallbackQuery, pending: String): ExecuteStatus {
        val action = SearchFilterAction.entries.firstOrNull { it.callbackData == callbackQuery.data }
            ?: return ExecuteStatus.NOTHING
        val flow = when (action) {
            SearchFilterAction.FIND -> SearchSelection(0).encode()
            SearchFilterAction.CATEGORY -> StepCode.MANAGE_TRANSACTIONS.name
            else -> action.callbackData
        }
        val screen = ExpectedScreen(StepCode.MANAGE_TRANSACTIONS, pending)
        if (!contextRepository.updateFlowContext(chatId = chatId, flow = flow, expectedScreen = screen)) {
            return ExecuteStatus.NOTHING
        }
        when (action) {
            SearchFilterAction.RESET_PERIOD -> searchContextRepository.updatePeriod(chatId)
            SearchFilterAction.RESET_CATEGORY -> searchContextRepository.clearCategory(chatId)
            else -> Unit
        }

        return ExecuteStatus.FINAL
    }

    override fun execute(chatId: Long, callbackQuery: CallbackQuery) = ExecuteStatus.NOTHING
}
