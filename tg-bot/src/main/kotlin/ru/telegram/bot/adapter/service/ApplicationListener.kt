package ru.telegram.bot.adapter.service

import mu.KLogging
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Lazy
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.enums.StepType
import ru.telegram.bot.adapter.dto.enums.TransactionBuilderAction
import ru.telegram.bot.adapter.event.InlineScreenCallback
import ru.telegram.bot.adapter.event.TgReceivedCallbackEvent
import ru.telegram.bot.adapter.event.TgReceivedMessageEvent
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.LogicContext
import ru.telegram.bot.adapter.strategy.StepContext

/**
 * Центральный оркестратор адаптера
 */
@Component
class ApplicationListener(
    private val logicContext: LogicContext, // Основная бизнес логика
    private val stepContext: StepContext, // Выбор следующего этапа
    private val chatContextRepository: ChatContextRepository, // Слой СУБД
    private val messageService: MessageService // Сервис, который формирует объект для отправки сообщения в бота
) {

    companion object : KLogging()
    inner class Message {
        /**
         * Publish [TgStepMessageEvent] if next step is available
         * @param event consumes data from [ReceiverService]
         * Consumes [TgReceivedMessageEvent]
         */
        @EventListener // todo обосновать логику
        fun onApplicationEvent(event: TgReceivedMessageEvent) {
            logger.info { "$$$ ApplicationListener TgReceivedMessageEvent: $event" }
            val chatId = event.chatId
            val step = event.stepCode
            val token = if (step.requiresReservation()) chatContextRepository.getUser(chatId)?.text ?: return else null
            val pending = token?.let {
                chatContextRepository.reserveScreen(chatId = chatId, step = step, token = it) ?: return
            }
            val next = try {
                logicContext.execute(chatId = chatId, message = event.message, stepCode = step)
                stepContext.next(chatId, step)
            } catch (error: Exception) {
                if (pending != null) chatContextRepository.replaceCallbackToken(chatId, step, pending, token)
                throw error
            }
            if (next == null) {
                if (pending != null) chatContextRepository.replaceCallbackToken(chatId, step, pending, token)
            } else if (pending == null) {
                stepMessageBean().onApplicationEvent(TgStepMessageEvent(chatId, next))
            } else if (chatContextRepository.advanceCallbackStep(chatId, step, pending, next)) {
                messageService.sendMessageToBot(chatId, next)
            }
        }
    }

    inner class StepMessage {
        /**
         * Single point for change user dialogue step
         * Send msg to tg-bot
         * @param event consumes data from [ru.telegram.bot.adapter.strategy.command.common.AbstractCommand], [MessageService], [Message], [CallbackMessage]
         * Consumes [TgStepMessageEvent]
         */
        @EventListener
        fun onApplicationEvent(event: TgStepMessageEvent) {
            logger.info { "$$$ ApplicationListener.StepMessage TgStepMessageEvent data: \nchantId: ${event.chatId}\n stepCode:${event.stepCode}" }
            // Обновляем шаг в бд (тут, а не в Step\Chooser классах)
            chatContextRepository.updateUserStep(event.chatId, event.stepCode)
            // Отправляем сообщение в бота (и формируем)
            messageService.sendMessageToBot(event.chatId, event.stepCode)
        }
    }

    inner class CallbackMessage {
        /**
         * Publish [TgStepMessageEvent] if next step is available
         * @param event consumes data from [ReceiverService]
         * Consumes [TgReceivedCallbackEvent]
         */
        @EventListener
        fun onApplicationEvent(event: TgReceivedCallbackEvent) {
            logger.info { "$$$ ApplicationListener.CallbackMessage TgReceivedCallbackEvent: $event" }
            val data = event.callback.data
            if (data != null && data.startsWith(TransactionBuilderAction.CALLBACK_PREFIX)) {
                val next = chatContextRepository.consumePreviewAction(event.chatId, data) ?: return
                stepMessageBean().onApplicationEvent(TgStepMessageEvent(event.chatId, next))
                return
            }
            val entryStep = logicContext.callbackStep(data)
            val step = entryStep ?: event.stepCode
            if (entryStep == null && step.requiresReservation()) {
                val source = event.callback.screenSource(event.chatId, step)
                if (source == null) messageService.answerUnavailableCallback(event.callback.id)
                else processReserved(source, event)
                return
            }
            if (entryStep == null && !chatContextRepository.acceptInlineCallback(event.chatId, step, event.callback)) return
            processCallback(event, step)
        }

        private fun processCallback(event: TgReceivedCallbackEvent, step: StepCode) {
            val outcome = logicContext.execute(event.chatId, event.callback, step)
            val target = destination(event, step, outcome) ?: return
            stepMessageBean().onApplicationEvent(TgStepMessageEvent(event.chatId, target))
        }

        private fun destination(event: TgReceivedCallbackEvent, step: StepCode, outcome: ExecuteStatus): StepCode? =
            when (outcome) {
                ExecuteStatus.HANDLED -> null
                ExecuteStatus.NOTHING -> {
                    messageService.answerUnavailableCallback(event.callback.id)
                    null
                }
                ExecuteStatus.BACK -> stepContext.prev(event.chatId, step)
                ExecuteStatus.FINAL -> stepContext.next(event.chatId, step)
            }

        private fun processReserved(source: InlineScreenCallback, event: TgReceivedCallbackEvent) {
            val chatId = source.chatId
            val pending = chatContextRepository.reserveScreen(source)
            if (pending == null) {
                messageService.answerUnavailableCallback(source.callbackId)
                return
            }
            try {
                val outcome = logicContext.executeGuarded(chatId, event.callback, source.step, pending)
                if (outcome == null) {
                    if (!chatContextRepository.consumeCallback(chatId, source.step, pending)) return
                    processCallback(event, source.step)
                    return
                }
                if (outcome == ExecuteStatus.HANDLED) return
                val target = destination(event, source.step, outcome)
                if (target == null) {
                    chatContextRepository.replaceCallbackToken(chatId, source.step, pending, source.token)
                    return
                }
                if (!chatContextRepository.advanceCallbackStep(chatId, source.step, pending, target)) {
                    messageService.answerUnavailableCallback(source.callbackId)
                    return
                }
                if (target.type == StepType.INLINE_KEYBOARD_MARKUP && target.botPause) {
                    val token = messageService.deliverInlineScreen(source, target)
                    check(chatContextRepository.replaceCallbackToken(chatId, target, pending, token))
                } else {
                    messageService.sendMessageToBot(chatId, target)
                }
                messageService.answerCallback(source.callbackId)
            } catch (error: Exception) {
                if (error is ValidationException) {
                    chatContextRepository.replaceCallbackToken(chatId, source.step, pending, source.token)
                }
                logger.warn(error) { "Не удалось обработать callback для чата $chatId" }
                val notice = if (error is ValidationException) error.message else "Не удалось обновить экран. Вернитесь в меню через /menu."
                messageService.answerCallback(source.callbackId, notice)
            }
        }
    }

    /**
     * Бин поступления сообщения от пользователя
     */
    @Bean
    @Lazy
    fun messageBean(): Message = Message()

    /**
     * Бин отправки сообщения ботом
     */
    @Bean
    @Lazy
    fun stepMessageBean(): StepMessage = StepMessage()

    /**
     * Бин, который срабатывает в момент клика по кнопке
     */
    @Bean
    @Lazy
    fun callbackMessageBean(): CallbackMessage = CallbackMessage()

}
