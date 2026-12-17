package ru.telegram.bot.adapter.strategy.logic.transaction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.telegram.telegrambots.meta.api.objects.chat.Chat
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.ExpectedScreen
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.formCallbackQuery
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.service.getInlineKeyboardMarkup
import ru.telegram.bot.adapter.utils.Constants.Button.NO
import ru.telegram.bot.adapter.utils.Constants.Button.YES

@ExtendWith(MockitoExtension::class)
class AskDeleteTransactionChooserTest {
    @Mock lateinit var repository: ChatContextRepository
    @InjectMocks lateinit var chooser: AskDeleteTransactionChooser

    private val screen = ExpectedScreen(StepCode.ASK_DELETE_TRANSACTION, "pending")

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `accepts a current explicit answer`(answer: Boolean) {
        whenever(repository.updateAccept(chatId = CHAT_ID, accept = answer, expectedScreen = screen)).thenReturn(true)

        val result = chooser.executeGuarded(CHAT_ID, callback(if (answer) YES else NO), "pending")

        assertAll(
            { assertEquals(ExecuteStatus.FINAL, result) },
            { verify(repository).updateAccept(chatId = CHAT_ID, accept = answer, expectedScreen = screen) }
        )
    }

    @Test
    fun `rejects a stale confirmation`() {
        assertEquals(ExecuteStatus.NOTHING, chooser.executeGuarded(CHAT_ID, callback(YES), "stale"))
    }

    @Test
    fun `ignores an unknown button without writing an answer`() {
        assertAll(
            { assertEquals(ExecuteStatus.NOTHING, chooser.executeGuarded(CHAT_ID, callback("UNKNOWN"), "pending")) },
            { verifyNoInteractions(repository) }
        )
    }

    private fun callback(data: String) = formCallbackQuery(data).apply {
        message = Message.builder().messageId(17).chat(Chat(CHAT_ID, "private"))
            .replyMarkup(listOf(MarkupDataDto(text = "Answer", callbackData = data)).getInlineKeyboardMarkup()).build()
    }
}
