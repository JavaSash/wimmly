package ru.telegram.bot.adapter.strategy.logic.transaction

import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.SearchFilterAction
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser

@Component
class SearchTransactionsChooser(
    private val searchContextRepository: SearchContextRepository,
    private val publisher: ApplicationEventPublisher // TODO нарушение архитектуры?
) : CallbackChooser {

    override fun execute(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus {
        val action = SearchFilterAction.entries.firstOrNull { it.callbackData == callbackQuery.data }
            ?: return ExecuteStatus.FINAL

        when (action) {
            SearchFilterAction.RESET_PERIOD -> searchContextRepository.updatePeriod(chatId)
            SearchFilterAction.RESET_CATEGORY -> searchContextRepository.clearCategory(chatId)
            SearchFilterAction.PERIOD, SearchFilterAction.CATEGORY, SearchFilterAction.FIND -> Unit
        }

        publisher.publishEvent(TgStepMessageEvent(chatId, action.nextStep))
        return ExecuteStatus.FINAL
    }
}
