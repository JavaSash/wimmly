package ru.telegram.bot.adapter.strategy.logic.transaction

import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.event.TgReturnToSearchResultsEvent
import ru.telegram.bot.adapter.service.EditTransactionService
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser
import ru.telegram.bot.adapter.strategy.logic.common.MessageChooser
import ru.telegram.bot.adapter.strategy.logic.common.hasInlineButton
import ru.telegram.bot.adapter.strategy.logic.common.inlineScreen
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage.Companion.saveButton

@Component
class EditTransactionChooser(
    private val editTransactionService: EditTransactionService,
    private val publisher: ApplicationEventPublisher
) : MessageChooser, CallbackChooser {

    override fun execute(chatId: Long, message: Message) {
        editTransactionService.handleText(chatId, message.text.orEmpty())
    }

    override fun executeGuarded(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus? {
        val action = callbackQuery.data ?: return null
        if (!editTransactionService.returnsToSearch(chatId, action)) return null
        if (!callbackQuery.hasInlineButton()) return ExecuteStatus.NOTHING
        val source = callbackQuery.inlineScreen(chatId, StepCode.EDIT_TRANSACTION) ?: return ExecuteStatus.NOTHING
        publisher.publishEvent(TgReturnToSearchResultsEvent(source, save = action == saveButton.callbackData))
        return ExecuteStatus.HANDLED
    }

    override fun execute(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus {
        editTransactionService.handleCallback(chatId, callbackQuery.data.orEmpty())
        return ExecuteStatus.HANDLED
    }
}