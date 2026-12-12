package ru.telegram.bot.adapter.strategy.logic.transaction

import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.SearchPageAction
import ru.telegram.bot.adapter.dto.enums.SearchTransition
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.event.TgSearchResultsActionEvent
import ru.telegram.bot.adapter.event.TgOpenSearchCardEvent
import ru.telegram.bot.adapter.event.TgEditSearchCardEvent
import ru.telegram.bot.adapter.event.TgDeleteSearchCardEvent
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser
import ru.telegram.bot.adapter.strategy.logic.common.hasInlineButton
import ru.telegram.bot.adapter.strategy.logic.common.inlineScreen
import ru.telegram.bot.adapter.utils.SearchPageCallbackCodec

@Component
class SearchResultsChooser(private val publisher: ApplicationEventPublisher) : CallbackChooser {

    override val callbackPrefix: String = SearchPageCallbackCodec.PREFIX

    override fun execute(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus {
        val callback = SearchPageCallbackCodec.parse(callbackQuery.data) ?: return ExecuteStatus.NOTHING
        if (callback.action == SearchPageAction.PREV && callback.page == 0) return ExecuteStatus.NOTHING
        if (callback.action == SearchPageAction.NEXT && callback.page == Int.MAX_VALUE) return ExecuteStatus.NOTHING
        val step = when (callback.action) {
            SearchPageAction.RETURN, SearchPageAction.EDIT, SearchPageAction.DELETE -> StepCode.SEARCH_RESULT_CARD
            else -> StepCode.SEARCH_RESULTS
        }
        if ((step == StepCode.SEARCH_RESULT_CARD || callback.action == SearchPageAction.OPEN) && !callbackQuery.hasInlineButton()) {
            return ExecuteStatus.NOTHING
        }

        val screen = callbackQuery.inlineScreen(chatId, step) { SearchPageCallbackCodec.token(callback, it) }
            ?: return ExecuteStatus.NOTHING
        val event: Any = when (callback.action) {
            SearchPageAction.FILTERS -> TgStepMessageEvent(chatId, StepCode.MANAGE_TRANSACTIONS, screen)
            SearchPageAction.MENU -> TgStepMessageEvent(chatId, StepCode.MAIN_MENU, screen)
            SearchPageAction.PREV -> TgSearchResultsActionEvent(screen, SearchTransition.PAGE, callback.page - 1)
            SearchPageAction.OPEN -> TgOpenSearchCardEvent(screen, callback.page, checkNotNull(callback.displayId))
            SearchPageAction.EDIT -> TgEditSearchCardEvent(screen, callback.page, checkNotNull(callback.displayId))
            SearchPageAction.DELETE -> TgDeleteSearchCardEvent(screen, callback.page, checkNotNull(callback.displayId))
            SearchPageAction.RETURN -> TgSearchResultsActionEvent(screen, SearchTransition.RETURN_FROM_CARD, callback.page)
            SearchPageAction.NEXT -> TgSearchResultsActionEvent(screen, SearchTransition.PAGE, callback.page + 1)
        }
        publisher.publishEvent(event)
        return ExecuteStatus.HANDLED
    }
}
