package ru.telegram.bot.adapter.strategy.data.transaction

import org.springframework.stereotype.Repository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.strategy.data.common.AbstractRepository
import ru.telegram.bot.adapter.strategy.dto.SearchTransactionsDto
import ru.telegram.bot.adapter.utils.Constants.Transaction.DATE_FORMAT
import ru.telegram.bot.adapter.utils.Constants.Transaction.INCOME
import ru.telegram.bot.adapter.utils.Constants.Transaction.INCOME_RU
import ru.telegram.bot.adapter.utils.Constants.Transaction.EXPENSE_RU
import ru.telegram.bot.adapter.utils.Constants.Transaction.UNKNOWN_CATEGORY
import ru.telegram.bot.adapter.utils.formatDate

@Repository
class SearchTransactionsRepository(
    private val searchContextRepository: SearchContextRepository,
    private val categoryRepository: SelectCategoryRepository
) : AbstractRepository<SearchTransactionsDto>() {

    override fun getData(chatId: Long): SearchTransactionsDto {
        val context = searchContextRepository.findById(chatId)
        val from = context?.dateFrom
        val toExclusive = context?.dateTo
        val period = if (from != null && toExclusive != null) {
            "${from.formatDate(DATE_FORMAT)} — ${toExclusive.minusSeconds(1).formatDate(DATE_FORMAT)}"
        } else null

        val type = context?.type
        val category = context?.category
        val categoryLabel = if (type != null && category != null) {
            val typeLabel = if (type == INCOME) INCOME_RU else EXPENSE_RU
            val categoryName = categoryRepository.getCategoryNames(type)[category] ?: UNKNOWN_CATEGORY
            "$typeLabel · $categoryName"
        } else null

        return SearchTransactionsDto(period = period, category = categoryLabel)
    }
}
