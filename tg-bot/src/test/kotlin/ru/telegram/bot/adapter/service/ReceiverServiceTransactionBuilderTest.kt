package ru.telegram.bot.adapter.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import org.springframework.context.ApplicationEventPublisher
import org.telegram.telegrambots.meta.api.objects.Update
import org.telegram.telegrambots.meta.api.objects.User
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.enums.TransactionBuilderAction
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.formCallbackQuery
import ru.telegram.bot.adapter.repository.ChatContextRepository

@ExtendWith(MockitoExtension::class)
class ReceiverServiceTransactionBuilderTest {
    @Mock
    private lateinit var publisher: ApplicationEventPublisher

    @Mock
    private lateinit var chatContext: ChatContextRepository

    @Mock
    private lateinit var user: User

    private lateinit var receiver: ReceiverService

    @BeforeEach
    fun setup() {
        whenever(user.id).thenReturn(CHAT_ID)
        receiver = ReceiverService(publisher, chatContext)
    }

    @ParameterizedTest
    @EnumSource(TransactionBuilderAction::class)
    fun `only a current preview action advances the dialog`(action: TransactionBuilderAction) {
        val step = when (action) {
            TransactionBuilderAction.DATE -> StepCode.ENTER_DATE
            TransactionBuilderAction.COMMENT -> StepCode.ENTER_COMMENT
            TransactionBuilderAction.DONE -> StepCode.CREATE_TRANSACTION
        }
        val token = "current"
        val oldToken = "old"
        val current = update(action.callbackData(token))
        whenever(chatContext.consumeTransactionPreview(CHAT_ID, oldToken)).thenReturn(false)
        whenever(chatContext.consumeTransactionPreview(CHAT_ID, token)).thenReturn(true, false)

        receiver.execute(update(action.callbackData(oldToken)))
        verifyNoInteractions(publisher)

        receiver.execute(current)
        receiver.execute(current)

        val event = argumentCaptor<TgStepMessageEvent>()
        assertAll(
            { verify(publisher).publishEvent(event.capture()) },
            { assertEquals(CHAT_ID, event.firstValue.chatId) },
            { assertEquals(step, event.firstValue.stepCode) },
            { verifyNoMoreInteractions(publisher) }
        )
    }

    @ParameterizedTest
    @ValueSource(strings = ["trx:DONE", "trx:DATE:", "trx:UNKNOWN:current"])
    fun `malformed preview action does not advance the dialog`(data: String) {
        receiver.execute(update(data))

        verifyNoInteractions(chatContext, publisher)
    }

    private fun update(data: String): Update {
        return Update().apply {
            callbackQuery = formCallbackQuery(data).apply { from = user }
        }
    }
}
