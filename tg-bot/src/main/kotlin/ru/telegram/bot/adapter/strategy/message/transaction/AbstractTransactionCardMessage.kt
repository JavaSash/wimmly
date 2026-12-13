package ru.telegram.bot.adapter.strategy.message.transaction

import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.dto.TransactionCardAction
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.strategy.dto.DataModel
import ru.telegram.bot.adapter.strategy.message.common.AbstractSendMessage

abstract class AbstractTransactionCardMessage<T : DataModel>(messageWriter: MessageWriter) : AbstractSendMessage<T>(messageWriter) {

    protected fun actionButtons(callback: (TransactionCardAction) -> String): List<MarkupDataDto> =
        TransactionCardAction.entries.map { action ->
            MarkupDataDto(text = action.button, callbackData = callback(action))
        }
}
