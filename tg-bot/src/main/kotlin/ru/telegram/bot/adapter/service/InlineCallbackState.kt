package ru.telegram.bot.adapter.service

import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.enums.StepType
import ru.telegram.bot.adapter.dto.enums.TransactionBuilderAction
import ru.telegram.bot.adapter.event.TgInlineMessageSentEvent
import ru.telegram.bot.adapter.repository.ChatContextRepository

@Component
class InlineCallbackState(private val chatContextRepository: ChatContextRepository) {

    @EventListener
    fun rememberInlineMessage(event: TgInlineMessageSentEvent) {
        if (event.searchToken != null) {
            chatContextRepository.replaceCallbackToken(event.chatId, StepCode.SEARCH_RESULTS, null, event.searchToken)
        } else {
            chatContextRepository.updateText(event.chatId, event.messageId.toString())
        }
    }
}

internal fun ChatContextRepository.acceptInlineCallback(
    chatId: Long,
    stepCode: StepCode,
    callback: CallbackQuery
): Boolean = when {
    stepCode == StepCode.SEARCH_RESULTS || stepCode == StepCode.SEARCH_RESULT_CARD -> false
    stepCode == StepCode.TRANSACTION_BUILDER -> false // Превью проверяется по своему токену.
    stepCode.type == StepType.INLINE_KEYBOARD_MARKUP -> consumeInlineMessage(chatId, stepCode, callback)
    else -> stepCode == StepCode.BUTTON_RESPONSE || stepCode == StepCode.PHOTO_BUTTON
}

internal fun ChatContextRepository.consumePreviewAction(chatId: Long, data: String): StepCode? {
    val payload = data.removePrefix(TransactionBuilderAction.CALLBACK_PREFIX)
    val action = TransactionBuilderAction.entries.firstOrNull { it.name == payload.substringBefore(':') } ?: return null
    val token = payload.substringAfter(':', missingDelimiterValue = "")
    if (token.isEmpty() || !consumeTransactionPreview(chatId, token)) return null
    return action.nextStep
}

private fun ChatContextRepository.consumeInlineMessage(
    chatId: Long,
    stepCode: StepCode,
    callback: CallbackQuery
): Boolean {
    val message = callback.message ?: return false
    val messageId = message.messageId ?: return false
    if (message.chatId != chatId || callback.data == null) return false
    return consumeCallback(chatId = chatId, stepCode = stepCode, token = messageId.toString())
}
