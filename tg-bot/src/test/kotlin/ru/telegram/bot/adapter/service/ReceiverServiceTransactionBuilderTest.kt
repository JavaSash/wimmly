package ru.telegram.bot.adapter.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.*
import org.springframework.context.ApplicationEventPublisher
import org.telegram.telegrambots.meta.api.objects.Update
import org.telegram.telegrambots.meta.api.objects.User
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.event.TgReceivedCallbackEvent
import ru.telegram.bot.adapter.formCallbackQuery
import ru.telegram.bot.adapter.repository.ChatContextRepository

@ExtendWith(MockitoExtension::class)
class ReceiverServiceTransactionBuilderTest {
    @Mock lateinit var publisher: ApplicationEventPublisher
    @Mock lateinit var chatContext: ChatContextRepository

    @ParameterizedTest
    @ValueSource(strings = ["trx:DONE:current", "trx:DATE:old", "trx:UNKNOWN:current", "card:EDIT:1"])
    fun `receiver forwards callback after cleanup without selecting next dialog step`(data: String) {
        val callback = formCallbackQuery(data).apply { from = User(CHAT_ID, "Tester", false) }
        val update = Update().apply { callbackQuery = callback }
        val receiver = ReceiverService(publisher, chatContext)

        receiver.execute(update)

        val event = argumentCaptor<TgReceivedCallbackEvent>()
        verify(publisher).publishEvent(event.capture())
        org.junit.jupiter.api.assertAll(
            { assertEquals(callback, event.firstValue.callback) },
            { assertEquals(StepCode.FINAL, event.firstValue.stepCode) },
            { verify(chatContext, never()).consumeTransactionPreview(any(), any()) },
            { verify(chatContext, never()).updateUserStep(any(), any()) }
        )
    }
}
