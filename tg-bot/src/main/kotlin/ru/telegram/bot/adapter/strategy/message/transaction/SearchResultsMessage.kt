package ru.telegram.bot.adapter.strategy.message.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.dto.enums.SearchPageAction
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.strategy.dto.SearchPageCallback
import ru.telegram.bot.adapter.strategy.dto.SearchResultsDto
import ru.telegram.bot.adapter.strategy.message.common.AbstractSendMessage
import ru.telegram.bot.adapter.utils.SearchPageCallbackCodec

@Component
class SearchResultsMessage(messageWriter: MessageWriter) : AbstractSendMessage<SearchResultsDto>(messageWriter) {

    override fun inlineButtons(chatId: Long, data: SearchResultsDto?): List<MarkupDataDto> {
        val result = checkNotNull(data)
        fun button(row: Int, label: String, action: SearchPageAction): MarkupDataDto {
            val callback = SearchPageCallback(result.version, result.page, action)
            return MarkupDataDto(row, label, SearchPageCallbackCodec.encode(callback))
        }

        return buildList {
            if (result.page > 0) add(button(0, "← Назад", SearchPageAction.PREV))
            if (result.hasNext) add(button(0, "Далее →", SearchPageAction.NEXT))
            add(button(1, "Фильтры", SearchPageAction.FILTERS))
            add(button(1, "Меню", SearchPageAction.MENU))
        }
    }
}
