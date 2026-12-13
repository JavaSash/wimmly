package ru.telegram.bot.adapter.strategy

import mu.KLogging
import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser
import ru.telegram.bot.adapter.strategy.logic.common.MessageChooser

/**
 * Main logic
 */
@Component
class LogicContext(
    private val telegramCallbackChooser: Map<StepCode, CallbackChooser>,
    private val telegramMessageChooser: Map<StepCode, MessageChooser>
) {
    companion object: KLogging()
// todo обосновать расширение функционала этого класса
    fun callbackStep(data: String?): StepCode? = telegramCallbackChooser.entries.firstOrNull { (_, chooser) ->
        chooser.callbackPrefix?.let { data?.startsWith(it) } == true
    }?.key

    fun execute(chatId: Long, message: Message, stepCode: StepCode) {
        logger.info { "$$$ LogicContext.execute with params\nchat: $chatId\nmessage: $message\nstep: $stepCode" }
        telegramMessageChooser[stepCode]?.execute(chatId = chatId, message = message)
    }
    // todo обосновать расширение функционала этого класса
    internal fun executeGuarded(chatId: Long, callbackQuery: CallbackQuery, stepCode: StepCode, pending: String): ExecuteStatus? =
        telegramCallbackChooser[stepCode]?.executeGuarded(chatId, callbackQuery, pending)

    fun execute(chatId: Long, callbackQuery: CallbackQuery, stepCode: StepCode): ExecuteStatus {
        logger.info { "$$$ LogicContext.execute with callback and params\nchat: $chatId\ncallback: $callbackQuery\nstep: $stepCode" }
        return telegramCallbackChooser[stepCode]
            ?.execute(chatId = chatId, callbackQuery = callbackQuery)
            ?: throw IllegalStateException("Callback not found")
    }
}
