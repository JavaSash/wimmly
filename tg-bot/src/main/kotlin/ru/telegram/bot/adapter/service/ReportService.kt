package ru.telegram.bot.adapter.service

import org.springframework.stereotype.Service
import ru.telegram.bot.adapter.dto.view.CategoryInfo
import ru.telegram.bot.adapter.strategy.data.transaction.SelectCategoryRepository
import ru.telegram.bot.adapter.utils.Constants.Transaction.EXPENSE
import ru.telegram.bot.adapter.utils.Constants.Transaction.INCOME
import ru.telegram.bot.adapter.utils.Constants.Transaction.UNKNOWN_CATEGORY
import ru.telegram.bot.adapter.utils.formatMoney
import java.math.BigDecimal
import java.math.RoundingMode

@Service
class ReportService(private val categoryRepository: SelectCategoryRepository) {

    fun prepareCategories(
        categories: Map<String, BigDecimal>,
        totalAmount: BigDecimal,
        isExpense: Boolean = false
    ): List<CategoryInfo> {
        if (categories.isEmpty()) {
            return emptyList()
        }

        val categoryNames = categoryRepository.getCategoryNames(if (isExpense) EXPENSE else INCOME)
        return categories.entries
            .sortedByDescending { it.value }
            .map { (categoryKey, amount) ->
                CategoryInfo(
                    name = categoryNames[categoryCode(categoryKey)] ?: UNKNOWN_CATEGORY,
                    amount = amount,
                    formattedAmount = amount.formatMoney(groupThousands = true),
                    percentage = calculatePercentage(totalAmount = totalAmount, amount = amount),
                    isExpense = isExpense
                )
            }
    }

    private fun categoryCode(categoryKey: String): String =
        // budget передаёт ключи карты в виде Income(code=..., description=...) или Expense(code=..., description=...).
        if (categoryKey.startsWith("Income(code=") || categoryKey.startsWith("Expense(code=")) {
            categoryKey.substringAfter("(code=").substringBeforeLast(", description=")
        } else categoryKey

    private fun calculatePercentage(totalAmount: BigDecimal, amount: BigDecimal): String =
        if (totalAmount > BigDecimal.ZERO) {
            val percent = amount.multiply(100.toBigDecimal())
                .divide(totalAmount, 1, RoundingMode.HALF_UP)
            "${percent}%"
        } else "0%"
}
