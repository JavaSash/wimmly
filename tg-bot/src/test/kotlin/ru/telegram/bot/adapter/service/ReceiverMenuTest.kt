package ru.telegram.bot.adapter.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.springframework.context.ApplicationEventPublisher
import org.telegram.telegrambots.meta.api.objects.Update
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.enums.BotCommand
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.event.TgReceivedMessageEvent
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.formChatContext
import ru.telegram.bot.adapter.repository.ChatContextRepository

@ExtendWith(MockitoExtension::class)
class ReceiverMenuTest {
    @Mock
    private lateinit var publisher: ApplicationEventPublisher
    @Mock
    private lateinit var chatContext: ChatContextRepository
    @Mock
    private lateinit var message: Message
    @InjectMocks
    private lateinit var receiver: ReceiverService

    @ParameterizedTest
    @CsvSource(
        "MAIN_MENU, Добавить доход, ADD_INCOME", "MAIN_MENU, Добавить расход, ADD_EXPENSE",
        "MAIN_MENU, Найти транзакции, SEARCH_TRANSACTIONS", "MAIN_MENU, Удалить транзакцию, DELETE_TRANSACTION",
        "MAIN_MENU, Баланс, BALANCE", "MAIN_MENU, Справка, HELP", "MAIN_MENU, О боте, INFO",
        "REPORTS, За сегодня, REPORT_TODAY", "REPORTS, За неделю, REPORT_WEEK",
        "REPORTS, За месяц, REPORT_MONTH", "REPORTS, За год, REPORT_YEAR", "REPORTS, Назад, MENU"
    )
    fun `keyboard labels invoke the matching command in their menu`(step: StepCode, label: String, expected: BotCommand) {
        val commands = mutableListOf<BotCommand>()

        receiver.execute(update(step, label)) { command, _ -> commands.add(command) }

        assertAll(
            { assertEquals(listOf(expected), commands) },
            { verifyNoInteractions(publisher) }
        )
    }

    @Test
    fun `reports button opens the reports submenu after a completed scenario`() {
        receiver.execute(update(null, "Отчёты"))

        val event = argumentCaptor<TgStepMessageEvent>()
        verify(publisher).publishEvent(event.capture())
        assertAll(
            { assertEquals(CHAT_ID, event.firstValue.chatId) },
            { assertEquals(StepCode.REPORTS, event.firstValue.stepCode) }
        )
    }

    @Test
    fun `balance label stays a comment while awaiting transaction text`() {
        val commands = mutableListOf<BotCommand>()

        receiver.execute(update(StepCode.ENTER_COMMENT, "Баланс")) { command, _ -> commands.add(command) }

        val event = argumentCaptor<TgReceivedMessageEvent>()
        verify(publisher).publishEvent(event.capture())
        assertAll(
            { assertEquals(StepCode.ENTER_COMMENT, event.firstValue.stepCode) },
            { assertEquals("Баланс", event.firstValue.message.text) },
            { assertEquals(emptyList<BotCommand>(), commands) }
        )
    }

    private fun update(step: StepCode?, text: String): Update {
        whenever(message.chatId).thenReturn(CHAT_ID)
        whenever(message.text).thenReturn(text)
        whenever(chatContext.getUser(CHAT_ID)).thenReturn(formChatContext().copy(stepCode = step?.name))
        return Update().apply { message = this@ReceiverMenuTest.message }
    }
}
