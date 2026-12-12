package ru.telegram.bot.adapter.strategy.message.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.dto.enums.SearchPageAction
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.strategy.dto.SearchPageCallback
import ru.telegram.bot.adapter.strategy.dto.SearchResultCardDto
import ru.telegram.bot.adapter.strategy.message.common.AbstractSendMessage
import ru.telegram.bot.adapter.utils.SearchPageCallbackCodec

@Component
class SearchResultCardMessage(
    messageWriter: MessageWriter,
    private val createMessage: CreateTransactionMessage
) : AbstractSendMessage<SearchResultCardDto>(messageWriter) {

    override fun message(data: SearchResultCardDto?): String =
        messageWriter.process(classStepCode(), createMessage.toItem(checkNotNull(data).transaction))

    override fun inlineButtons(chatId: Long, data: SearchResultCardDto?): List<MarkupDataDto> {
        val card = checkNotNull(data)
        val callback = SearchPageCallback(card.version, card.page, SearchPageAction.RETURN)
        val edit = SearchPageCallback(card.version, card.page, SearchPageAction.EDIT, card.transaction.displayId)
        val delete = SearchPageCallback(card.version, card.page, SearchPageAction.DELETE, card.transaction.displayId)
        return listOf(
            MarkupDataDto(rowPos = 1, text = "К результатам", callbackData = SearchPageCallbackCodec.encode(callback)),
            MarkupDataDto(text = "Редактировать", callbackData = SearchPageCallbackCodec.encode(edit)),
            MarkupDataDto(text = "Удалить", callbackData = SearchPageCallbackCodec.encode(delete))
        )
    }
}
