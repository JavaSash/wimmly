package ru.telegram.bot.adapter.service

import mu.KLogging
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Lazy
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.enums.StepType
import ru.telegram.bot.adapter.dto.enums.TransactionBuilderAction
import ru.telegram.bot.adapter.event.InlineScreenCallback
import ru.telegram.bot.adapter.event.TgEditSearchCardEvent
import ru.telegram.bot.adapter.event.TgReturnToSearchResultsEvent
import ru.telegram.bot.adapter.event.TgOpenSearchCardEvent
import ru.telegram.bot.adapter.event.TgReceivedCallbackEvent
import ru.telegram.bot.adapter.event.TgReceivedMessageEvent
import ru.telegram.bot.adapter.event.TgSearchResultsActionEvent
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.LogicContext
import ru.telegram.bot.adapter.strategy.StepContext
import ru.telegram.bot.adapter.strategy.data.transaction.ShowTransactionsRepository
import ru.telegram.bot.adapter.strategy.dto.SearchResultCardDto
import java.util.UUID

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
        @EventListener
        fun onApplicationEvent(event: TgReceivedMessageEvent) {
            logger.info { "$$$ ApplicationListener TgReceivedMessageEvent: $event" }
            logicContext.execute(chatId = event.chatId, message = event.message, stepCode = event.stepCode)
            val nextStepCode = stepContext.next(event.chatId, event.stepCode)
            if (nextStepCode != null) {
                stepMessageBean().onApplicationEvent(
                    TgStepMessageEvent(
                        chatId = event.chatId,
                        stepCode = nextStepCode
                    )
                )
            }
        }
    }

    inner class StepMessage {
        @Autowired
        private lateinit var menuStateService: MenuStateService

        @Autowired
        private lateinit var editService: EditTransactionService

        @Autowired
        private lateinit var editDraftService: EditTransactionDraftService

        /**
         * Single point for change user dialogue step
         * Send msg to tg-bot
         * @param event consumes data from [ru.telegram.bot.adapter.strategy.command.common.AbstractCommand], [MessageService], [Message], [CallbackMessage]
         * Consumes [TgStepMessageEvent]
         */
        @EventListener
        fun onApplicationEvent(event: TgStepMessageEvent) {
            val source = event.source
            if (source != null) {
                deliverTransition(source, event.stepCode)
                return
            }

            logger.info { "$$$ ApplicationListener.StepMessage TgStepMessageEvent data: \nchantId: ${event.chatId}\n stepCode:${event.stepCode}" }
            // Обновляем шаг в бд (тут, а не в Step\Chooser классах)
            chatContextRepository.updateUserStep(event.chatId, event.stepCode)
            // Отправляем сообщение в бота (и формируем)
            messageService.sendMessageToBot(event.chatId, event.stepCode)
        }

        @EventListener
        fun onApplicationEvent(event: TgEditSearchCardEvent) {
            val source = event.source
            withInlineScreen(source) { pending ->
                if (!editService.startFromSearch(source.chatId, event.displayId, event.page, pending)) {
                    chatContextRepository.replaceCallbackToken(source.chatId, source.step, pending, source.token)
                    return@withInlineScreen "Транзакция недоступна"
                }

                null
            }
        }

        @EventListener
        fun onApplicationEvent(event: TgReturnToSearchResultsEvent) {
            val pending = "pending:${UUID.randomUUID()}"
            if (!chatContextRepository.replaceCallbackToken(event.chatId, StepCode.EDIT_TRANSACTION, null, pending)) return
            try {
                val delivered = messageService.deliverSearchPage(event.chatId, event.page)
                editDraftService.finishSearchEdit(event.chatId, pending, delivered.searchToken)
            } catch (error: Exception) {
                chatContextRepository.replaceCallbackToken(event.chatId, StepCode.EDIT_TRANSACTION, pending, null)
                throw error
            }
        }

        private fun deliverTransition(source: InlineScreenCallback, nextStep: StepCode) {
            require(nextStep == StepCode.MAIN_MENU || nextStep.type == StepType.INLINE_KEYBOARD_MARKUP)

            withInlineScreen(source) { pending ->
                val messageId = messageService.deliverStepScreen(source.chatId, nextStep)
                if (nextStep == StepCode.MAIN_MENU) {
                    menuStateService.resetToMainMenu(source.chatId, source.step, pending)
                } else {
                    chatContextRepository.advanceCallbackStep(source.chatId, source.step, pending, nextStep, messageId.toString())
                }
                null
            }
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
            if (entryStep == null && !chatContextRepository.acceptInlineCallback(
                    chatId = event.chatId, stepCode = step, callback = event.callback
                )) return
            val nextStepCode = when (logicContext.execute(event.chatId, event.callback, step)) {
                ExecuteStatus.FINAL -> { // Если бизнес процесс одобрил переход на новый этап
                    stepContext.next(event.chatId, step)
                }
                ExecuteStatus.NOTHING -> {
                    messageService.answerUnavailableCallback(event.callback.id)
                    null
                }
            }
            if (nextStepCode != null) {
                // редирект на событие TelegramStepMessageEvent
                stepMessageBean().onApplicationEvent(
                    TgStepMessageEvent(
                        chatId = event.chatId,
                        stepCode = nextStepCode
                    )
                )
            }
        }
    }

    inner class SearchScreenHandler(private val transactions: ShowTransactionsRepository) {

        @EventListener
        fun onApplicationEvent(event: TgSearchResultsActionEvent) {
            val source = event.source
            withInlineScreen(source) { pending ->
                val delivered = messageService.deliverSearchPage(source.chatId, event.page, source.messageId)
                chatContextRepository.advanceCallbackStep(
                    source.chatId, source.step, pending, StepCode.SEARCH_RESULTS, delivered.searchToken
                )
                null
            }
        }

        @EventListener
        fun onApplicationEvent(event: TgOpenSearchCardEvent) {
            val source = event.source
            withInlineScreen(source) { pending ->
                val transaction = transactions.findOwnedTransaction(source.chatId, event.displayId)
                if (transaction == null) {
                    chatContextRepository.replaceCallbackToken(source.chatId, source.step, pending, source.token)
                    return@withInlineScreen "Транзакция недоступна"
                }

                val card = SearchResultCardDto(transaction, event.page)
                val token = messageService.deliverSearchCard(source.chatId, source.messageId, card)
                chatContextRepository.advanceCallbackStep(
                    source.chatId, source.step, pending, StepCode.SEARCH_RESULT_CARD, token
                )
                null
            }
        }
    }

    private fun withInlineScreen(source: InlineScreenCallback, deliver: (String) -> String?) {
        val pending = "pending:${UUID.randomUUID()}"
        if (!chatContextRepository.replaceCallbackToken(source.chatId, source.step, source.token, pending)) {
            messageService.answerUnavailableCallback(source.callbackId)
            return
        }

        val notice = try {
            deliver(pending)
        } catch (error: Exception) {
            val restored = chatContextRepository.replaceCallbackToken(source.chatId, source.step, pending, source.token)
            logger.warn(error) { "Could not deliver inline screen for chat ${source.chatId}" }
            if (restored) "Не удалось обновить экран. Попробуйте ещё раз"
            else "Не удалось обновить экран. Вернитесь в главное меню через /menu"
        }
        messageService.answerCallback(source.callbackId, notice)
    }

    @Bean
    @Lazy
    fun searchScreenHandlerBean(transactions: ShowTransactionsRepository): SearchScreenHandler = SearchScreenHandler(transactions)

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
