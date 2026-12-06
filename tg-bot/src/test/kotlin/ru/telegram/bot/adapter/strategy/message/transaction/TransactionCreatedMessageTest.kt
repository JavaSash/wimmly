package ru.telegram.bot.adapter.strategy.message.transaction

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.whenever
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.config.FreemarkerConfig
import ru.telegram.bot.adapter.formTransactionRs
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.strategy.data.transaction.SelectCategoryRepository
import java.time.Instant

@ExtendWith(MockitoExtension::class)
class TransactionCreatedMessageTest {
    @Mock lateinit var categories: SelectCategoryRepository
    private val writer = MessageWriter(FreemarkerConfig().freeMarkerConfigurer().apply { afterPropertiesSet() })

    @ParameterizedTest
    @ValueSource(strings = ["INCOME", "EXPENSE"])
    fun `new confirmation template retains saved card data and escapes user input`(type: String) {
        val transaction = formTransactionRs(type = type).copy(
            displayId = 42L, comment = "<b>shop</b> & cafe", createdAt = Instant.parse("2026-12-05T12:00:00Z")
        )
        whenever(categories.getCategoryNames(type)).thenReturn(mapOf(transaction.category to "Category"))
        val oldMessage = CreateTransactionMessage(writer, categories)
        val card = TransactionCreatedMessage(writer)
        val item = oldMessage.toItem(transaction)

        val text = card.message(item)
        val buttons = card.inlineButtons(CHAT_ID, item)

        assertAll(
            { assertEquals(oldMessage.render(transaction).trim(), text.trim()) },
            { assertTrue(text.contains("#42")) },
            { assertTrue(text.contains("&lt;b&gt;shop&lt;/b&gt; &amp; cafe")) },
            { assertEquals(listOf("Редактировать", "Удалить"), buttons.map { it.text }) },
            { assertEquals(listOf("card:EDIT:42", "card:DELETE:42"), buttons.map { it.callbackData }) }
        )
    }
}
