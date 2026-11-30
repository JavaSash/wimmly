package ru.telegram.bot.adapter.strategy.message.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.dto.enums.TransactionBuilderAction
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.strategy.dto.TransactionBuilderDto
import ru.telegram.bot.adapter.strategy.message.common.AbstractSendMessage
import java.util.UUID

@Component
class TransactionBuilderMessage(
    messageWriter: MessageWriter,
    private val chatContextRepository: ChatContextRepository
) : AbstractSendMessage<TransactionBuilderDto>(messageWriter) {

    override fun inlineButtons(chatId: Long, data: TransactionBuilderDto?): List<MarkupDataDto> {
        val token = UUID.randomUUID().toString()
        chatContextRepository.updateText(chatId, token)
        return TransactionBuilderAction.entries.map { action ->
            MarkupDataDto(text = action.label, callbackData = action.callbackData(token))
        }
    }
}
