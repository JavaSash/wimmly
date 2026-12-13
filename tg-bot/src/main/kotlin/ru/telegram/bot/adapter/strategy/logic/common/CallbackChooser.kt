package ru.telegram.bot.adapter.strategy.logic.common

import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.event.InlineScreenCallback

/**
 * Implement only for buttons to get user answer (callback) for button
 */
interface CallbackChooser : Chooser {
    val callbackPrefix: String? get() = null

    /** Returns null when the callback uses the normal one-shot keyboard. */
    // TODO remove and use execute()
    fun executeGuarded(chatId: Long, callbackQuery: CallbackQuery, pending: String): ExecuteStatus? = null

    fun execute(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus
}

internal fun CallbackQuery.hasInlineButton(): Boolean =
    (message as? Message)?.replyMarkup?.keyboard?.any { row -> row.any { it.callbackData == data } } == true

internal fun CallbackQuery.inlineScreen(
    chatId: Long,
    step: StepCode,
    token: (Int) -> String = Int::toString
): InlineScreenCallback? {
    val source = message ?: return null
    val messageId = source.messageId ?: return null
    if (source.chatId != chatId || from?.id != chatId) return null
    return InlineScreenCallback(chatId, id, messageId, step, token(messageId))
}