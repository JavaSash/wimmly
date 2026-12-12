package ru.telegram.bot.adapter.strategy.logic.transaction

import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.SearchFilterAction
import ru.telegram.bot.adapter.dto.enums.SearchTransition
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.event.TgSearchResultsActionEvent
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser
import ru.telegram.bot.adapter.strategy.logic.common.inlineScreen

@Component
class ManageTransactionsChooser(
    private val searchContextRepository: SearchContextRepository,
    private val publisher: ApplicationEventPublisher
) : CallbackChooser {

    override fun executeGuarded(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus? {
        if (callbackQuery.data != SearchFilterAction.FIND.callbackData) return null
        val source = callbackQuery.inlineScreen(chatId, StepCode.MANAGE_TRANSACTIONS) ?: return ExecuteStatus.NOTHING
        publisher.publishEvent(TgSearchResultsActionEvent(source, SearchTransition.FIND, page = 0))
        return ExecuteStatus.HANDLED
    }

    override fun execute(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus {
        val action = SearchFilterAction.entries.firstOrNull { it.callbackData == callbackQuery.data }
            ?: return ExecuteStatus.FINAL

        when (action) {
            SearchFilterAction.RESET_PERIOD -> searchContextRepository.updatePeriod(chatId)
            SearchFilterAction.RESET_CATEGORY -> searchContextRepository.clearCategory(chatId)
            SearchFilterAction.FIND -> return executeGuarded(chatId, callbackQuery) ?: ExecuteStatus.NOTHING
            SearchFilterAction.PERIOD, SearchFilterAction.CATEGORY -> Unit
        }

        publisher.publishEvent(TgStepMessageEvent(chatId, action.nextStep))
        return ExecuteStatus.HANDLED
    }
}
