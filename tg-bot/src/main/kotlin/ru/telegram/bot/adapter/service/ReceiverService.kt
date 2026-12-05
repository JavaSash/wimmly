package ru.telegram.bot.adapter.service

import mu.KLogging
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import org.telegram.telegrambots.meta.api.objects.Update
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.dto.enums.BotCommand
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.enums.StepType
import ru.telegram.bot.adapter.dto.enums.TransactionBuilderAction
import ru.telegram.bot.adapter.event.TgReceivedCallbackEvent
import ru.telegram.bot.adapter.event.TgReceivedMessageEvent
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.repository.ChatContextRepository

/**
 * Receive user's text or button meta info
 * If button - publish callback event
 * If text - publish msg event
 *
 * Event-Driven Architecture + State Machine
 */
@Service
class ReceiverService(
    private val applicationEventPublisher: ApplicationEventPublisher,
    private val chatContextRepository: ChatContextRepository
) {

    companion object : KLogging()

    private val menuInputHandler = MenuInputHandler(applicationEventPublisher)

    /**
     * Main input method, defines update type
     * @param update - callbackQuery for button or message
     */
    fun execute(update: Update, runCommand: (BotCommand, Message) -> Unit = { _, _ -> }) {
        logger.info { "$$$ ReceiverService.execute with update: $update" }
        if (update.hasCallbackQuery()) { // button action
            callbackExecute(update.callbackQuery)
        } else if (update.hasMessage()) { // user msg
            messageExecute(update.message, runCommand)
        } else {
            throw IllegalStateException("Not yet supported")
        }
    }

    /**
     * Define current step from chat ctx and publish event about chat info, current step and msg
     */
    private fun messageExecute(message: Message, runCommand: (BotCommand, Message) -> Unit) {
        logger.info { "$$$ ReceiverService.messageExecute with msg: $message" }
        val chatId = message.chatId
        if (chatId <= 0) return
        val context = chatContextRepository.getUser(chatId) ?: return
        val stepCode = context.stepCode?.let(StepCode::valueOf)
        if (menuInputHandler.handle(stepCode = stepCode, message = message, runCommand = runCommand)) return
        if (stepCode == null || stepCode.type == StepType.NO_MESSAGE) return
        if (stepCode.type == StepType.INLINE_KEYBOARD_MARKUP && stepCode != StepCode.EDIT_TRANSACTION) return
        applicationEventPublisher.publishEvent(
            TgReceivedMessageEvent(
                chatId = chatId,
                stepCode = stepCode,
                message = message
            )
        )
    }

    /**
     * Define current step from chat ctx and publish event about chat info, current step and button callback
     */
    private fun callbackExecute(callback: CallbackQuery) {
        val chatId = callback.from.id
        val data = callback.data
        if (data != null && data.startsWith(TransactionBuilderAction.CALLBACK_PREFIX)) {
            val nextStep = chatContextRepository.consumePreviewAction(chatId, data) ?: return
            applicationEventPublisher.publishEvent(TgStepMessageEvent(chatId, nextStep))
            return
        }
        val stepCode = chatContextRepository.getUser(chatId)?.stepCode?.let(StepCode::valueOf) ?: return
        if (!chatContextRepository.acceptInlineCallback(chatId = chatId, stepCode = stepCode, callback = callback)) return

        applicationEventPublisher.publishEvent(
            TgReceivedCallbackEvent(
                chatId = chatId,
                stepCode = stepCode,
                callback = callback
            )
        )
    }

}
