package ru.telegram.bot.adapter.strategy.logic.transaction

import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.service.EditTransactionService
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser
import ru.telegram.bot.adapter.strategy.logic.common.MessageChooser
import ru.telegram.bot.adapter.strategy.logic.common.hasInlineButton
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage.Companion.saveButton

@Component
class EditTransactionChooser(
    private val editTransactionService: EditTransactionService
) : MessageChooser, CallbackChooser {

    override fun execute(chatId: Long, message: Message) {
        editTransactionService.handleText(chatId, message.text.orEmpty())
    }

    override fun executeGuarded(chatId: Long, callbackQuery: CallbackQuery, pending: String): ExecuteStatus? {
        val action = callbackQuery.data ?: return null
        if (!editTransactionService.returnsToSearch(chatId, action)) return null
        if (!callbackQuery.hasInlineButton()) return ExecuteStatus.NOTHING
        return if (editTransactionService.finishSearchEdit(chatId, pending, save = action == saveButton.callbackData)) {
            ExecuteStatus.BACK
        } else ExecuteStatus.NOTHING
    }

    override fun execute(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus {
        editTransactionService.handleCallback(chatId, callbackQuery.data.orEmpty())
        return ExecuteStatus.HANDLED
    }
}