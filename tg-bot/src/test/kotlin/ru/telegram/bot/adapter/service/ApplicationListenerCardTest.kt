package ru.telegram.bot.adapter.service

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.*
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.enums.TransactionBuilderAction
import ru.telegram.bot.adapter.event.TgReceivedCallbackEvent
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.LogicContext
import ru.telegram.bot.adapter.strategy.StepContext

@ExtendWith(MockitoExtension::class)
class ApplicationListenerCardTest {
    @Mock lateinit var logicContext: LogicContext
    @Mock lateinit var stepContext: StepContext
    @Mock lateinit var contextRepository: ChatContextRepository
    @Mock lateinit var messageService: MessageService
    @InjectMocks lateinit var listener: ApplicationListener

    @Test
    fun `card callback after cleanup goes through chooser step and standard message delivery`() {
        val callback = CallbackQuery().apply { data = "card:EDIT:1"; id = "callback-17" }
        whenever(logicContext.callbackStep(callback.data)).thenReturn(StepCode.TRANSACTION_CARD)
        whenever(logicContext.execute(CHAT_ID, callback, StepCode.TRANSACTION_CARD)).thenReturn(ExecuteStatus.FINAL)
        whenever(stepContext.next(CHAT_ID, StepCode.TRANSACTION_CARD)).thenReturn(StepCode.EDIT_TRANSACTION)

        listener.callbackMessageBean().onApplicationEvent(TgReceivedCallbackEvent(CHAT_ID, StepCode.FINAL, callback))

        inOrder(logicContext, stepContext, contextRepository, messageService) {
            verify(logicContext).execute(CHAT_ID, callback, StepCode.TRANSACTION_CARD)
            verify(stepContext).next(CHAT_ID, StepCode.TRANSACTION_CARD)
            verify(contextRepository).updateUserStep(CHAT_ID, StepCode.EDIT_TRANSACTION)
            verify(messageService).sendMessageToBot(CHAT_ID, StepCode.EDIT_TRANSACTION)
        }
    }

    @Test
    fun `rejected old card only answers callback and preserves dialog state`() {
        val callback = CallbackQuery().apply { data = "card:EDIT:1"; id = "callback-17" }
        whenever(logicContext.callbackStep(callback.data)).thenReturn(StepCode.TRANSACTION_CARD)
        whenever(logicContext.execute(CHAT_ID, callback, StepCode.TRANSACTION_CARD)).thenReturn(ExecuteStatus.NOTHING)

        listener.callbackMessageBean().onApplicationEvent(TgReceivedCallbackEvent(CHAT_ID, StepCode.ENTER_AMOUNT, callback))

        assertAll(
            { verify(messageService).answerUnavailableCallback(callback.id) },
            { verifyNoInteractions(stepContext, contextRepository) },
            { verify(messageService, never()).sendMessageToBot(any(), any()) }
        )
    }

    @ParameterizedTest
    @EnumSource(TransactionBuilderAction::class)
    fun `preview tokens are consumed by orchestrator exactly once`(action: TransactionBuilderAction) {
        val callback = CallbackQuery().apply { data = action.callbackData("current") }
        whenever(contextRepository.consumeTransactionPreview(CHAT_ID, "current")).thenReturn(true, false)
        val event = TgReceivedCallbackEvent(CHAT_ID, StepCode.TRANSACTION_BUILDER, callback)

        listener.callbackMessageBean().onApplicationEvent(event)
        listener.callbackMessageBean().onApplicationEvent(event)

        assertAll(
            { verify(contextRepository).updateUserStep(CHAT_ID, action.nextStep) },
            { verify(messageService).sendMessageToBot(CHAT_ID, action.nextStep) },
            { verifyNoInteractions(logicContext, stepContext) }
        )
    }
}
