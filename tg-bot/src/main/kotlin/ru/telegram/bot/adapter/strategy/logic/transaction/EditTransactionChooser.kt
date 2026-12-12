package ru.telegram.bot.adapter.strategy.logic.transaction

import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.service.EditTransactionService
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser
import ru.telegram.bot.adapter.strategy.logic.common.MessageChooser

@Component
class EditTransactionChooser(private val editTransactionService: EditTransactionService) : MessageChooser, CallbackChooser {

    override fun execute(chatId: Long, message: Message) {
        editTransactionService.handleText(chatId, message.text.orEmpty())
    }

    override fun execute(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus {
        editTransactionService.handleCallback(chatId, callbackQuery.data.orEmpty(), callbackQuery.message?.messageId)
        return ExecuteStatus.FINAL
    }
}