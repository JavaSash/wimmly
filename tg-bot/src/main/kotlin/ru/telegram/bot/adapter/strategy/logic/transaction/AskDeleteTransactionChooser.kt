package ru.telegram.bot.adapter.strategy.logic.transaction

import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import ru.telegram.bot.adapter.dto.ExpectedScreen
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser
import ru.telegram.bot.adapter.strategy.logic.common.hasInlineButton
import ru.telegram.bot.adapter.utils.Constants.Button.NO
import ru.telegram.bot.adapter.utils.Constants.Button.YES

@Component
class AskDeleteTransactionChooser(private val chatContextRepository: ChatContextRepository) : CallbackChooser {
    override fun execute(chatId: Long, callbackQuery: CallbackQuery) = ExecuteStatus.NOTHING

    override fun executeGuarded(chatId: Long, callbackQuery: CallbackQuery, pending: String): ExecuteStatus {
        if (!callbackQuery.hasInlineButton()) return ExecuteStatus.NOTHING
        val accept = when (callbackQuery.data) {
            YES -> true
            NO -> false
            else -> return ExecuteStatus.NOTHING
        }
        val saved = chatContextRepository.updateAccept(
            chatId = chatId, accept = accept, expectedScreen = ExpectedScreen(StepCode.ASK_DELETE_TRANSACTION, pending)
        )
        return if (saved) ExecuteStatus.FINAL else ExecuteStatus.NOTHING
    }
}
