package ru.telegram.bot.adapter.service

import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.enums.StepType
import ru.telegram.bot.adapter.dto.enums.TransactionBuilderAction
import ru.telegram.bot.adapter.event.InlineScreenCallback
import ru.telegram.bot.adapter.event.TgInlineMessageSentEvent
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.logic.common.inlineScreen
import ru.telegram.bot.adapter.utils.SearchPageCallbackCodec
import java.util.UUID

@Component
class InlineCallbackState(private val chatContextRepository: ChatContextRepository) {

    @EventListener
    fun rememberInlineMessage(event: TgInlineMessageSentEvent) {
        chatContextRepository.updateText(event.chatId, event.messageId.toString())
    }
}

private const val PENDING_SCREEN_PREFIX = "pending:"

internal fun String?.isScreenTransitionPending(): Boolean = this?.startsWith(PENDING_SCREEN_PREFIX) == true
// TODO решение вызывает сомнения за счёт нахождения вне логических компонентов
internal fun StepCode.requiresReservation(): Boolean = when (this) {
    StepCode.SEARCH_RESULTS, StepCode.TRANSACTION_CARD, StepCode.MANAGE_TRANSACTIONS,
    StepCode.EDIT_TRANSACTION, StepCode.ASK_DELETE_TRANSACTION -> true
    else -> false
}
// TODO решение вызывает сомнения за счёт нахождения вне логических компонентов
internal fun CallbackQuery.screenSource(chatId: Long, step: StepCode): InlineScreenCallback? {
    if (step != StepCode.SEARCH_RESULTS && step != StepCode.TRANSACTION_CARD) return inlineScreen(chatId, step)
    val callback = SearchPageCallbackCodec.parse(data) ?: return null
    return inlineScreen(chatId, step) { SearchPageCallbackCodec.token(callback, it) }
}
// TODO решение вызывает сомнения за счёт нахождения вне логических компонентов
internal fun ChatContextRepository.reserveScreen(source: InlineScreenCallback): String? =
    reserveScreen(chatId = source.chatId, step = source.step, token = source.token)

internal fun ChatContextRepository.reserveScreen(chatId: Long, step: StepCode, token: String): String? {
    if (token.isScreenTransitionPending()) return null
    val pending = PENDING_SCREEN_PREFIX + UUID.randomUUID()
    return pending.takeIf { replaceCallbackToken(chatId, step, token, pending) }
}
// TODO решение вызывает сомнения за счёт нахождения вне логических компонентов
internal fun ChatContextRepository.acceptInlineCallback(
    chatId: Long,
    stepCode: StepCode,
    callback: CallbackQuery
): Boolean = when {
    stepCode.requiresReservation() -> false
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
