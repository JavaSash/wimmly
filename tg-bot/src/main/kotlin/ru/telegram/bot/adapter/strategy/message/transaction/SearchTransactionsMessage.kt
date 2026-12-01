package ru.telegram.bot.adapter.strategy.message.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.dto.enums.SearchFilterAction
import ru.telegram.bot.adapter.strategy.dto.SearchTransactionsDto
import ru.telegram.bot.adapter.strategy.message.common.AbstractSendMessage

@Component
class SearchTransactionsMessage(messageWriter: MessageWriter) : AbstractSendMessage<SearchTransactionsDto>(messageWriter) {

    override fun inlineButtons(chatId: Long, data: SearchTransactionsDto?): List<MarkupDataDto> =
        SearchFilterAction.entries.filter {
            when (it) {
                SearchFilterAction.RESET_PERIOD -> data?.period != null
                SearchFilterAction.RESET_CATEGORY -> data?.category != null
                else -> true
            }
        }.map { MarkupDataDto(rowPos = it.row, text = it.title, callbackData = it.callbackData) }
}
