package ru.telegram.bot.adapter.strategy.logic.transaction

import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.SearchPageAction
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.event.InlineScreenCallback
import ru.telegram.bot.adapter.event.TgSearchResultsActionEvent
import ru.telegram.bot.adapter.event.TgOpenSearchCardEvent
import ru.telegram.bot.adapter.event.TgEditSearchCardEvent
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser
import ru.telegram.bot.adapter.utils.SearchPageCallbackCodec

@Component
class SearchResultsChooser(private val publisher: ApplicationEventPublisher) : CallbackChooser {

    override val callbackPrefix: String = SearchPageCallbackCodec.PREFIX

    override fun execute(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus {
        val callback = SearchPageCallbackCodec.parse(callbackQuery.data) ?: return ExecuteStatus.NOTHING
        val source = callbackQuery.message ?: return ExecuteStatus.NOTHING
        val messageId = source.messageId ?: return ExecuteStatus.NOTHING
        if (source.chatId != chatId || callback.action == SearchPageAction.PREV && callback.page == 0) {
            return ExecuteStatus.NOTHING
        }

        if (callback.action == SearchPageAction.EDIT &&
            (source as? Message)?.replyMarkup?.keyboard?.any { row -> row.any { it.callbackData == callbackQuery.data } } != true
        ) return ExecuteStatus.NOTHING

        val screen = InlineScreenCallback(
            chatId = chatId,
            callbackId = callbackQuery.id,
            messageId = messageId,
            step = if (callback.action == SearchPageAction.RETURN || callback.action == SearchPageAction.EDIT) StepCode.SEARCH_RESULT_CARD else StepCode.SEARCH_RESULTS,
            token = SearchPageCallbackCodec.token(callback, messageId)
        )
        val event: Any = when (callback.action) {
            SearchPageAction.FILTERS -> TgStepMessageEvent(chatId, StepCode.SEARCH_TRANSACTIONS, screen)
            SearchPageAction.MENU -> TgStepMessageEvent(chatId, StepCode.MAIN_MENU, screen)
            SearchPageAction.PREV -> TgSearchResultsActionEvent(screen, callback.page - 1)
            SearchPageAction.OPEN -> TgOpenSearchCardEvent(screen, callback.page, checkNotNull(callback.displayId))
            SearchPageAction.EDIT -> TgEditSearchCardEvent(screen, callback.page, checkNotNull(callback.displayId))
            SearchPageAction.RETURN -> TgSearchResultsActionEvent(screen, callback.page)
            SearchPageAction.NEXT -> TgSearchResultsActionEvent(screen, callback.page + 1)
        }
        publisher.publishEvent(event)
        return ExecuteStatus.FINAL
    }
}
