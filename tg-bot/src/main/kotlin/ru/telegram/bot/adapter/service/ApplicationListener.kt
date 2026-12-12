package ru.telegram.bot.adapter.service

import mu.KLogging
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Lazy
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.SearchTransition
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.enums.StepType
import ru.telegram.bot.adapter.dto.enums.TransactionBuilderAction
import ru.telegram.bot.adapter.event.InlineScreenCallback
import ru.telegram.bot.adapter.event.TgConfirmSearchDeleteEvent
import ru.telegram.bot.adapter.event.TgDeleteSearchCardEvent
import ru.telegram.bot.adapter.event.TgEditSearchCardEvent
import ru.telegram.bot.adapter.event.TgOpenSearchCardEvent
import ru.telegram.bot.adapter.event.TgReceivedCallbackEvent
import ru.telegram.bot.adapter.event.TgReceivedMessageEvent
import ru.telegram.bot.adapter.event.TgReturnToSearchResultsEvent
import ru.telegram.bot.adapter.event.TgSearchResultsActionEvent
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.LogicContext
import ru.telegram.bot.adapter.strategy.StepContext
import ru.telegram.bot.adapter.strategy.data.transaction.ShowTransactionsRepository
import ru.telegram.bot.adapter.strategy.dto.SearchResultCardDto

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

        private fun deliverTransition(source: InlineScreenCallback, nextStep: StepCode) {
            require(nextStep == StepCode.MAIN_MENU || nextStep.type == StepType.INLINE_KEYBOARD_MARKUP)

            chatContextRepository.withInlineScreen(source, messageService) { pending ->
                val messageId = messageService.deliverStepScreen(source.chatId, nextStep)
                if (nextStep == StepCode.MAIN_MENU) {
                    menuStateService.resetToMainMenu(source.chatId, source.step, pending)
                } else {
                    chatContextRepository.advanceCallbackStep(source.chatId, source.step, pending, nextStep, messageId.toString())
                }
            }
        }
    }

    inner class CallbackMessage {
        @Autowired
        private lateinit var editService: EditTransactionService

        @Autowired
        private lateinit var searchDeletion: SearchCardDeletionService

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
            val guarded = if (entryStep == null) logicContext.executeGuarded(event.chatId, event.callback, step) else null
            val outcome = guarded ?: run {
                if (entryStep == null && !chatContextRepository.acceptInlineCallback(
                        chatId = event.chatId, stepCode = step, callback = event.callback
                    )) return
                logicContext.execute(event.chatId, event.callback, step)
            }
            val nextStepCode = when (outcome) {
                ExecuteStatus.HANDLED -> null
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

        @EventListener
        fun onApplicationEvent(event: TgEditSearchCardEvent) {
            val source = event.source
            withSearchTransition(source, SearchTransition.EDIT_CARD) { nextStep, pending ->
                val edit = editService.prepareSearchEdit(source.chatId, event.displayId)
                    ?: throw ValidationException("Транзакция недоступна")
                val messageId = messageService.deliverStepScreen(source.chatId, nextStep, edit.item)
                editService.startSearchEdit(
                    source.chatId, edit.transaction, event.page, source.step, nextStep, pending, messageId
                )
            }
        }

        @EventListener
        fun onApplicationEvent(event: TgReturnToSearchResultsEvent) {
            val source = event.source
            withSearchTransition(source, SearchTransition.RETURN_FROM_EDIT) { nextStep, pending ->
                val page = editService.prepareSearchReturn(source.chatId, pending, event.save)
                    ?: return@withSearchTransition false
                val delivered = messageService.deliverSearchPage(source.chatId, page)
                editService.finishSearchEdit(source.chatId, source.step, nextStep, pending, delivered.token)
            }
        }

        @EventListener
        fun onApplicationEvent(event: TgDeleteSearchCardEvent) {
            val source = event.source
            withSearchTransition(source, SearchTransition.DELETE_CARD) { nextStep, pending ->
                val flow = searchDeletion.prepareConfirmation(source.chatId, event.page, event.displayId)
                val messageId = messageService.deliverStepScreen(source.chatId, nextStep)
                chatContextRepository.advanceCallbackStep(source.chatId, source.step, pending, nextStep, messageId.toString(), flow)
            }
        }

        @EventListener
        fun onApplicationEvent(event: TgConfirmSearchDeleteEvent) {
            val source = event.source
            val action = if (event.confirmed) SearchTransition.RETURN_FROM_DELETE else SearchTransition.CANCEL_DELETE
            withSearchTransition(source, action) { nextStep, pending ->
                val result = searchDeletion.prepareReturn(source.chatId, pending, event.confirmed)
                    ?: return@withSearchTransition false
                val card = result.card
                val target = if (card != null || event.confirmed) nextStep
                    else stepContext.next(source.step, SearchTransition.RETURN_FROM_DELETE) ?: return@withSearchTransition false
                val delivered = if (card != null) {
                    messageService.deliverSearchCard(source.chatId, previousMessageId = null, card = card)
                } else {
                    messageService.deliverSearchPage(source.chatId, result.page)
                }
                chatContextRepository.advanceCallbackStep(
                    source.chatId, source.step, pending, target, delivered.token, StepCode.MANAGE_TRANSACTIONS.name
                )
            }
        }
    }

    inner class SearchScreenHandler(private val transactions: ShowTransactionsRepository) {

        @EventListener
        fun onApplicationEvent(event: TgSearchResultsActionEvent) {
            val source = event.source
            withSearchTransition(source, event.action) { nextStep, pending ->
                val delivered = messageService.deliverSearchPage(source.chatId, event.page, source.messageId)
                chatContextRepository.advanceCallbackStep(source.chatId, source.step, pending, nextStep, delivered.token)
            }
        }

        @EventListener
        fun onApplicationEvent(event: TgOpenSearchCardEvent) {
            val source = event.source
            withSearchTransition(source, SearchTransition.OPEN_CARD) { nextStep, pending ->
                val transaction = transactions.findOwnedTransaction(source.chatId, event.displayId)
                    ?: throw ValidationException("Транзакция недоступна")
                val card = SearchResultCardDto(transaction, event.page)
                val delivered = messageService.deliverSearchCard(source.chatId, source.messageId, card)
                chatContextRepository.advanceCallbackStep(source.chatId, source.step, pending, nextStep, delivered.token)
            }
        }
    }

    private fun withSearchTransition(
        source: InlineScreenCallback,
        action: SearchTransition,
        deliverAndCommit: (StepCode, String) -> Boolean
    ) {
        chatContextRepository.withInlineScreen(source, messageService) { pending ->
            val nextStep = stepContext.next(source.step, action) ?: return@withInlineScreen false
            deliverAndCommit(nextStep, pending)
        }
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
