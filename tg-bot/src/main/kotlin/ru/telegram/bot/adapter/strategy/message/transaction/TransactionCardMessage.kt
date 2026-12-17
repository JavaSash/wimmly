package ru.telegram.bot.adapter.strategy.message.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.dto.TransactionCardAction
import ru.telegram.bot.adapter.dto.enums.SearchPageAction
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.strategy.dto.SearchPageCallback
import ru.telegram.bot.adapter.strategy.dto.SearchResultCardDto
import ru.telegram.bot.adapter.utils.SearchPageCallbackCodec

@Component
class TransactionCardMessage(
    messageWriter: MessageWriter,
    private val createMessage: CreateTransactionMessage
) : AbstractTransactionCardMessage<SearchResultCardDto>(messageWriter) {

    override fun message(data: SearchResultCardDto?): String =
        messageWriter.process(classStepCode(), createMessage.toItem(checkNotNull(data).transaction))

    override fun inlineButtons(chatId: Long, data: SearchResultCardDto?): List<MarkupDataDto> {
        val card = checkNotNull(data)
        val back = SearchPageCallback(version = card.version, page = card.page, action = SearchPageAction.RETURN)
        // todo это не ответственность месседж класса определение флоу
        val label = if (card.from == StepCode.SEARCH_RESULTS.name) "К результатам" else "В меню"
        val returnButton = MarkupDataDto(rowPos = 1, text = label, callbackData = SearchPageCallbackCodec.encode(back))
        return listOf(returnButton) + actionButtons { action ->
            val searchAction = when (action) {
                TransactionCardAction.EDIT -> SearchPageAction.EDIT
                TransactionCardAction.DELETE -> SearchPageAction.DELETE
            }
            SearchPageCallbackCodec.encode(back.copy(action = searchAction, displayId = card.transaction.displayId))
        }
    }
}
