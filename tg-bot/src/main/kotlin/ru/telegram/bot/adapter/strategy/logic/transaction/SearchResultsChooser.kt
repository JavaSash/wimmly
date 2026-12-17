package ru.telegram.bot.adapter.strategy.logic.transaction

import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import ru.telegram.bot.adapter.dto.ExpectedScreen
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.SearchPageAction
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.SearchSelection
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser
import ru.telegram.bot.adapter.strategy.logic.common.hasInlineButton
import ru.telegram.bot.adapter.utils.SearchPageCallbackCodec

@Component
class SearchResultsChooser(private val contextRepository: ChatContextRepository) : CallbackChooser {
    override fun executeGuarded(chatId: Long, callbackQuery: CallbackQuery, pending: String): ExecuteStatus {
        val callback = SearchPageCallbackCodec.parse(callbackQuery.data) ?: return ExecuteStatus.NOTHING
        if (!callbackQuery.hasInlineButton()) return ExecuteStatus.NOTHING
        val page = callback.page
        val flow = when (callback.action) {
            SearchPageAction.PREV -> if (page > 0) SearchSelection(page - 1).encode() else return ExecuteStatus.NOTHING
            SearchPageAction.NEXT -> if (page < Int.MAX_VALUE) SearchSelection(page + 1).encode() else return ExecuteStatus.NOTHING
            SearchPageAction.OPEN -> SearchSelection(page, callback.displayId ?: return ExecuteStatus.NOTHING).encode()
            SearchPageAction.FILTERS -> StepCode.MANAGE_TRANSACTIONS.name
            SearchPageAction.MENU -> SearchPageAction.MENU.name
            else -> return ExecuteStatus.NOTHING
        }
        val screen = ExpectedScreen(StepCode.SEARCH_RESULTS, pending)
        if (!contextRepository.updateFlowContext(chatId = chatId, flow = flow, expectedScreen = screen)) return ExecuteStatus.NOTHING
        return if (callback.action == SearchPageAction.FILTERS) ExecuteStatus.BACK else ExecuteStatus.FINAL
    }

    override fun execute(chatId: Long, callbackQuery: CallbackQuery) = ExecuteStatus.NOTHING
}
