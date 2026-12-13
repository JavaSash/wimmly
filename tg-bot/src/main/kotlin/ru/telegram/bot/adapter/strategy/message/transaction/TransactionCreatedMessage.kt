package ru.telegram.bot.adapter.strategy.message.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.dto.TransactionCardAction
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.strategy.dto.TransactionItem

@Component
class TransactionCreatedMessage(messageWriter: MessageWriter) : AbstractTransactionCardMessage<TransactionItem>(messageWriter) {
    override fun inlineButtons(chatId: Long, data: TransactionItem?): List<MarkupDataDto> =
        actionButtons { action ->
            "${TransactionCardAction.CALLBACK_PREFIX}${action.name}:${requireNotNull(data).displayId}"
        }
}
