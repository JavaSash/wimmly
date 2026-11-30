package ru.telegram.bot.adapter.strategy.message.transaction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullAndEmptySource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.whenever
import ru.telegram.bot.adapter.config.FreemarkerConfig
import ru.telegram.bot.adapter.formTransactionRs
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.strategy.data.transaction.SelectCategoryRepository
import ru.telegram.bot.adapter.utils.Constants.Transaction.EXPENSE
import ru.telegram.bot.adapter.utils.Constants.Transaction.INCOME
import java.math.BigDecimal
import java.time.Instant

@ExtendWith(MockitoExtension::class)
class CreateTransactionMessageTest {
    @Mock
    private lateinit var categories: SelectCategoryRepository

    private val writer = MessageWriter(FreemarkerConfig().freeMarkerConfigurer().apply { afterPropertiesSet() })
    private lateinit var message: CreateTransactionMessage

    @BeforeEach
    fun setup() {
        message = CreateTransactionMessage(writer, categories)
    }

    @Test
    fun `render should show saved expense data and escape the comment`() {
        val transaction = formTransactionRs(type = EXPENSE, category = "FOOD").copy(
            displayId = 1234,
            amount = BigDecimal("1500.50"),
            createdAt = Instant.parse("2026-11-25T12:00:00Z"),
            comment = "Покупки <магазин> & доставка",
        )
        whenever(categories.getCategoryNames(EXPENSE)).thenReturn(mapOf(transaction.category to "Еда"))

        assertEquals(
            """
            ✅ <b>Транзакция успешно добавлена!</b>

            Номер: #1234
            Тип: Расход
            Категория: Еда
            Сумма: 1 500.50 ₽
            Дата: 25.11.2026
            Комментарий: Покупки &lt;магазин&gt; &amp; доставка
            """.trimIndent(),
            message.render(transaction).trim()
        )
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = ["   "])
    fun `render should omit missing or blank comments for income`(comment: String?) {
        val transaction = formTransactionRs(type = INCOME, category = "SALARY").copy(comment = comment)
        whenever(categories.getCategoryNames(INCOME)).thenReturn(mapOf(transaction.category to "Зарплата"))

        val result = message.render(transaction)

        assertAll(
            { assertTrue("Тип: Доход" in result) },
            { assertTrue("Категория: Зарплата" in result) },
            { assertFalse("Комментарий:" in result) }
        )
    }

    @Test
    fun `render displays a localized fallback for an unknown category`() {
        val transaction = formTransactionRs(type = EXPENSE, category = "LEGACY")
        whenever(categories.getCategoryNames(EXPENSE)).thenReturn(emptyMap())

        val result = message.render(transaction)

        assertAll(
            { assertTrue("Категория: Неизвестная категория" in result) },
            { assertFalse(transaction.category in result) }
        )
    }
}
