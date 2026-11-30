package ru.telegram.bot.adapter.service

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.whenever
import org.mockito.kotlin.verifyNoInteractions
import ru.telegram.bot.adapter.TestConstants.Tx.AMOUNT_100
import ru.telegram.bot.adapter.TestConstants.Tx.AMOUNT_50
import ru.telegram.bot.adapter.TestConstants.Tx.FOOD_CATEGORY
import ru.telegram.bot.adapter.strategy.data.transaction.SelectCategoryRepository
import ru.telegram.bot.adapter.utils.Constants.Transaction.EXPENSE
import ru.telegram.bot.adapter.utils.Constants.Transaction.INCOME
import ru.telegram.bot.adapter.utils.formatMoney
import java.math.BigDecimal
import java.math.RoundingMode

@ExtendWith(MockitoExtension::class)
class ReportServiceTest {
    @Mock
    private lateinit var categoryRepository: SelectCategoryRepository

    private val reportService get() = ReportService(categoryRepository)

    @Test
    fun `prepareCategories with income stub returns correctly formatted categories`() {
        val names = SelectCategoryRepository.INCOME_CATEGORIES_STUB.associate { it.code to it.description }
        val categories = names.mapValues { AMOUNT_100 }
        val totalSum = categories.values.reduce(BigDecimal::add)
        whenever(categoryRepository.getCategoryNames(INCOME)).thenReturn(names)

        val result = reportService.prepareCategories(categories, totalSum)
        assertAll(
            { assertEquals(SelectCategoryRepository.INCOME_CATEGORIES_STUB.size, result.size) },
            { assertEquals(names.values.toList(), result.map { it.name }) },
            { assertTrue(result.all { it.formattedAmount == AMOUNT_100.formatMoney() }) },
            { assertEquals(totalSum, result.map { it.amount }.reduce(BigDecimal::add)) }, // общая сумма в ответе считается верно
            {// проверяем, что сумма процентов 100%
                val sumPercentages = result.map {
                    it.percentage.removeSuffix("%").toBigDecimal()
                }.reduce(BigDecimal::add)
                assertEquals(BigDecimal(100).setScale(1), sumPercentages.setScale(1))},
            { assertFalse(result.all { it.isExpense }) }
        )
    }

    @Test
    fun `prepareCategories with expense stub calculates percentages correctly`() {
        val names = SelectCategoryRepository.EXPENSE_CATEGORIES_STUB.take(3).associate { it.code to it.description }
        val categories = names.mapValues { BigDecimal(it.key.length * 10) }
        val total = categories.values.reduce(BigDecimal::add)
        whenever(categoryRepository.getCategoryNames(EXPENSE)).thenReturn(names)

        val result = reportService.prepareCategories(categories, total, isExpense = true)

        assertAll(
            { assertEquals(3, result.size) },
            { assertTrue(result.all { it.isExpense }) },
            {
                // Правильная проверка суммы процентов
                val sumPercentages = result.map { it.percentage.removeSuffix("%").toBigDecimal() }
                    .fold(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(0, RoundingMode.HALF_UP)
                assertEquals(BigDecimal(100), sumPercentages)
            }
        )
    }

    @Test
    fun `serialized categories use catalog names and keep distinct historical groups`() {
        val input = mapOf(
            "Expense(code=$FOOD_CATEGORY, description=Food)" to AMOUNT_100,
            "Expense(code=OLD_A, description=OLD_A)" to AMOUNT_50,
            "Expense(code=OLD_B, description=OLD_B)" to AMOUNT_50
        )
        val total = input.values.sumOf { it }
        whenever(categoryRepository.getCategoryNames(EXPENSE)).thenReturn(mapOf(FOOD_CATEGORY to "Еда"))

        val result = reportService.prepareCategories(categories = input, totalAmount = total, isExpense = true)

        assertAll(
            { assertEquals(listOf("Еда", "Неизвестная категория", "Неизвестная категория"), result.map { it.name }) },
            { assertEquals(listOf(AMOUNT_100, AMOUNT_50, AMOUNT_50), result.map { it.amount }) },
            { assertEquals(listOf("50.0%", "25.0%", "25.0%"), result.map { it.percentage }) },
            { assertEquals(total, result.sumOf { it.amount }) }
        )
    }

    @Test
    fun `prepareCategories returns empty list for empty input`() {
        val result = reportService.prepareCategories(emptyMap(), AMOUNT_100)
        assertAll(
            { assertTrue(result.isEmpty()) },
            { verifyNoInteractions(categoryRepository) }
        )
    }

    @Test
    fun `prepareCategories handles totalAmount zero`() {
        val input = mapOf(
            SelectCategoryRepository.INCOME_CATEGORIES_STUB.first().code to AMOUNT_50
        )
        whenever(categoryRepository.getCategoryNames(INCOME)).thenReturn(emptyMap())
        val result = reportService.prepareCategories(input, BigDecimal.ZERO)
        assertEquals("0%", result.first().percentage)
    }


}
