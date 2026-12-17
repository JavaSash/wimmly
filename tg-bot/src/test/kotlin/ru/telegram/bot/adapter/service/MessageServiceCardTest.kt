package ru.telegram.bot.adapter.service

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.*
import org.springframework.context.ApplicationEventPublisher
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery
import org.telegram.telegrambots.meta.api.methods.send.SendMessage
import org.telegram.telegrambots.meta.api.objects.message.Message
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.MessageModelDto
import ru.telegram.bot.adapter.dto.enums.SearchPageAction
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.event.TgInlineMessageSentEvent
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.formTransactionItem
import ru.telegram.bot.adapter.formTransactionRs
import ru.telegram.bot.adapter.strategy.MessageContext
import ru.telegram.bot.adapter.strategy.StepContext
import ru.telegram.bot.adapter.strategy.dto.DataModel
import ru.telegram.bot.adapter.strategy.dto.SearchResultCardDto
import ru.telegram.bot.adapter.strategy.message.transaction.CreateTransactionMessage
import ru.telegram.bot.adapter.strategy.message.transaction.TransactionCardMessage
import ru.telegram.bot.adapter.strategy.message.transaction.TransactionCreatedMessage
import ru.telegram.bot.adapter.utils.SearchPageCallbackCodec
import org.telegram.telegrambots.meta.generics.TelegramClient

@ExtendWith(MockitoExtension::class)
class MessageServiceCardTest {
    @Mock lateinit var telegramClient: TelegramClient
    @Mock lateinit var messageContext: MessageContext<DataModel>
    @Mock lateinit var applicationEventPublisher: ApplicationEventPublisher
    @Mock lateinit var stepContext: StepContext
    @Mock lateinit var writer: MessageWriter
    @Mock lateinit var creation: CreateTransactionMessage
    @InjectMocks lateinit var service: MessageService

    @Test
    fun `created card delivers both record actions before returning to menu`() {
        val data = formTransactionItem().copy(displayId = 42L)
        val buttons = TransactionCreatedMessage(writer).inlineButtons(CHAT_ID, data)
        whenever(messageContext.getMessage(CHAT_ID, StepCode.TRANSACTION_CREATED))
            .thenReturn(MessageModelDto(message = "Saved card", inlineButtons = buttons))
        whenever(stepContext.next(CHAT_ID, StepCode.TRANSACTION_CREATED)).thenReturn(StepCode.MENU)
        whenever(telegramClient.execute(any<SendMessage>())).thenReturn(Message.builder().messageId(17).build())

        service.sendMessageToBot(CHAT_ID, StepCode.TRANSACTION_CREATED)

        val request = argumentCaptor<SendMessage>()
        verify(telegramClient).execute(request.capture())
        val keyboard = (request.firstValue.replyMarkup as InlineKeyboardMarkup).keyboard
        val transition = argumentCaptor<TgStepMessageEvent>()
        assertAll(
            { assertEquals(listOf("Редактировать", "Удалить"), keyboard.single().map { it.text }) },
            { assertEquals(listOf("card:EDIT:42", "card:DELETE:42"), keyboard.single().map { it.callbackData }) },
            { assertEquals("html", request.firstValue.parseMode) },
            { assertEquals(CHAT_ID.toString(), request.firstValue.chatId) },
            { verify(applicationEventPublisher).publishEvent(transition.capture()) },
            { assertEquals(StepCode.MENU, transition.firstValue.stepCode) }
        )
        inOrder(telegramClient, applicationEventPublisher) {
            verify(telegramClient).execute(any<SendMessage>())
            verify(applicationEventPublisher).publishEvent(any<TgInlineMessageSentEvent>())
            verify(applicationEventPublisher).publishEvent(any<TgStepMessageEvent>())
        }
    }

    @Test
    fun `search card preserves the page and version in both actions and the back button`() {
        val record = formTransactionRs()
        val data = SearchResultCardDto(transaction = record, page = 2, from = StepCode.SEARCH_RESULTS.name)
        val message = TransactionCardMessage(writer, creation)
        val buttons = message.inlineButtons(CHAT_ID, data)
        val callbacks = buttons.map { SearchPageCallbackCodec.parse(it.callbackData) }

        assertAll(
            { assertEquals(listOf("К результатам", "Редактировать", "Удалить"), buttons.map { it.text }) },
            { assertEquals(listOf(SearchPageAction.RETURN, SearchPageAction.EDIT, SearchPageAction.DELETE), callbacks.map { it?.action }) },
            { assertEquals(listOf(null, record.displayId, record.displayId), callbacks.map { it?.displayId }) },
            { assertTrue(callbacks.all { it?.page == data.page && it.version == data.version }) }
        )
    }

    @Test
    fun `unavailable callback is answered without advancing or changing the dialog`() {
        service.answerUnavailableCallback("callback-42")

        val answer = argumentCaptor<AnswerCallbackQuery>()
        assertAll(
            { verify(telegramClient).execute(answer.capture()) },
            { assertEquals("callback-42", answer.firstValue.callbackQueryId) },
            { assertTrue(answer.firstValue.text.contains("/menu")) },
            { verifyNoInteractions(stepContext, applicationEventPublisher, messageContext) }
        )
    }

    @Test
    fun `delivery failure never registers a keyboard or advances the dialog`() {
        val buttons = TransactionCreatedMessage(writer).inlineButtons(CHAT_ID, formTransactionItem())
        whenever(messageContext.getMessage(CHAT_ID, StepCode.TRANSACTION_CREATED))
            .thenReturn(MessageModelDto(message = "Saved card", inlineButtons = buttons))
        whenever(telegramClient.execute(any<SendMessage>())).thenThrow(IllegalStateException("Telegram unavailable"))

        assertThrows<IllegalStateException> { service.sendMessageToBot(CHAT_ID, StepCode.TRANSACTION_CREATED) }
        verifyNoInteractions(stepContext, applicationEventPublisher)
    }

    @Test
    fun `persistent response can opt out of inline message registration`() {
        val buttons = TransactionCreatedMessage(writer).inlineButtons(CHAT_ID, formTransactionItem())
        val request = SendMessage.builder().chatId(CHAT_ID).text("Saved").replyMarkup(buttons.getInlineKeyboardMarkup()).build()

        service.sendResponse(chatId = CHAT_ID, response = request, registerInline = false)

        assertAll(
            { verify(telegramClient).execute(request) },
            { verifyNoInteractions(applicationEventPublisher) }
        )
    }

    @Test
    fun `inline response remembers the delivered message id`() {
        val buttons = TransactionCreatedMessage(writer).inlineButtons(CHAT_ID, formTransactionItem())
        val request = SendMessage.builder().chatId(CHAT_ID).text("Saved").replyMarkup(buttons.getInlineKeyboardMarkup()).build()
        whenever(telegramClient.execute(request)).thenReturn(Message.builder().messageId(17).build())

        service.sendResponse(CHAT_ID, request)

        val event = argumentCaptor<TgInlineMessageSentEvent>()
        assertAll(
            { verify(applicationEventPublisher).publishEvent(event.capture()) },
            { assertEquals(CHAT_ID, event.firstValue.chatId) },
            { assertEquals(17, event.firstValue.messageId) }
        )
    }
}
