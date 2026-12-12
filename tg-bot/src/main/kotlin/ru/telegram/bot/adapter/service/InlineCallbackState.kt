package ru.telegram.bot.adapter.service

import mu.KotlinLogging
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.enums.StepType
import ru.telegram.bot.adapter.dto.enums.TransactionBuilderAction
import ru.telegram.bot.adapter.event.InlineScreenCallback
import ru.telegram.bot.adapter.event.TgInlineMessageSentEvent
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.repository.ChatContextRepository
import java.util.UUID

@Component
class InlineCallbackState(private val chatContextRepository: ChatContextRepository) {

    @EventListener
    fun rememberInlineMessage(event: TgInlineMessageSentEvent) {
        chatContextRepository.updateText(event.chatId, event.messageId.toString())
    }
}

private val inlineScreenLogger = KotlinLogging.logger {}
private const val PENDING_SCREEN_PREFIX = "pending:"

internal fun String?.isScreenTransitionPending(): Boolean = this?.startsWith(PENDING_SCREEN_PREFIX) == true

internal fun ChatContextRepository.withInlineScreen(
    source: InlineScreenCallback,
    messageService: MessageService,
    deliverAndCommit: (String) -> Boolean
) {
    val pending = "$PENDING_SCREEN_PREFIX${UUID.randomUUID()}"
    if (!replaceCallbackToken(source.chatId, source.step, source.token, pending)) {
        messageService.answerUnavailableCallback(source.callbackId)
        return
    }

    val committed = try {
        deliverAndCommit(pending)
    } catch (error: Exception) {
        if (!replaceCallbackToken(source.chatId, source.step, pending, source.token)) {
            messageService.answerUnavailableCallback(source.callbackId)
            return
        }
        val notice = if (error is ValidationException) {
            error.message
        } else {
            inlineScreenLogger.warn(error) { "Could not deliver inline screen for chat ${source.chatId}" }
            "Не удалось обновить экран. Попробуйте ещё раз или вернитесь в меню через /menu."
        }
        messageService.answerCallback(source.callbackId, notice)
        return
    }
    if (committed) {
        messageService.answerCallback(source.callbackId)
    } else {
        replaceCallbackToken(source.chatId, source.step, pending, source.token)
        messageService.answerUnavailableCallback(source.callbackId)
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
