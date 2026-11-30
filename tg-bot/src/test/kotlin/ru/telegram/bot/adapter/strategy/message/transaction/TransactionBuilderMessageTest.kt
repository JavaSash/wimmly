package ru.telegram.bot.adapter.strategy.message.transaction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.config.FreemarkerConfig
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.strategy.dto.TransactionBuilderDto

@ExtendWith(MockitoExtension::class)
class TransactionBuilderMessageTest {
    @Mock
    private lateinit var chatContext: ChatContextRepository

    private val writer = MessageWriter(FreemarkerConfig().freeMarkerConfigurer().apply { afterPropertiesSet() })
    private lateinit var message: TransactionBuilderMessage
    private val initial = TransactionBuilderDto(type = "Расход", category = "Еда", amount = "100 ₽", formattedDate = null, comment = null)
    private val updated = initial.copy(formattedDate = "25.11.2026", comment = "<магазин>")

    @BeforeEach
    fun setup() {
        message = TransactionBuilderMessage(writer, chatContext)
    }

    @Test
    fun `preview shows optional fields only when present and escapes the comment`() {
        val initialText = message.message(initial)
        val dateOnlyText = message.message(initial.copy(formattedDate = updated.formattedDate))
        val commentOnlyText = message.message(initial.copy(comment = updated.comment))
        val updatedText = message.message(updated)
        val dateLine = "Дата: ${updated.formattedDate}"
        val commentLine = "Комментарий: &lt;магазин&gt;"

        assertAll(
            { assertTrue("Тип: ${initial.type}" in initialText) },
            { assertTrue("Категория: ${initial.category}" in initialText) },
            { assertTrue("Сумма: ${initial.amount}" in initialText) },
            { assertFalse("Дата:" in initialText) },
            { assertFalse("Комментарий:" in initialText) },
            { assertTrue(dateLine in dateOnlyText) },
            { assertFalse("Комментарий:" in dateOnlyText) },
            { assertFalse("Дата:" in commentOnlyText) },
            { assertTrue(commentLine in commentOnlyText) },
            { assertTrue(dateLine in updatedText) },
            { assertTrue(commentLine in updatedText) }
        )
    }

    @Test
    fun `each preview has three buttons in one row and a unique token`() {
        val previews = listOf(message.inlineButtons(CHAT_ID, initial), message.inlineButtons(CHAT_ID, updated))
        val tokens = argumentCaptor<String>()
        assertAll(
            { verify(chatContext, times(previews.size)).updateText(eq(CHAT_ID), tokens.capture()) },
            { assertNotEquals(tokens.firstValue, tokens.secondValue) },
            { previews.forEach { assertEquals(listOf("ввести дату", "ввести комментарий", "готово"), it.map { button -> button.text }) } },
            { previews.forEach { assertEquals(listOf(0, 0, 0), it.map { button -> button.rowPos }) } },
            { previews.zip(tokens.allValues).forEach { (buttons, token) -> assertEquals(expectedCallbacks(token), buttons.map { it.callbackData }) } }
        )
    }

    private fun expectedCallbacks(token: String) = listOf("trx:DATE:$token", "trx:COMMENT:$token", "trx:DONE:$token")
}
