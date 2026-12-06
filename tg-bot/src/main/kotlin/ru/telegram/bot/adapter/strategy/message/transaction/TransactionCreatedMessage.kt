package ru.telegram.bot.adapter.strategy.message.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.dto.TransactionCardAction
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.strategy.dto.TransactionItem
import ru.telegram.bot.adapter.strategy.message.common.AbstractSendMessage

@Component
class TransactionCreatedMessage(messageWriter: MessageWriter) : AbstractSendMessage<TransactionItem>(messageWriter) {
    override fun inlineButtons(chatId: Long, data: TransactionItem?): List<MarkupDataDto> =
        TransactionCardAction.entries.map {
            MarkupDataDto(text = it.button, callbackData = "${TransactionCardAction.CALLBACK_PREFIX}${it.name}:${requireNotNull(data).displayId}")
        }
}
