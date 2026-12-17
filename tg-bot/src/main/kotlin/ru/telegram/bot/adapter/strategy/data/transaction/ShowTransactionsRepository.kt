package ru.telegram.bot.adapter.strategy.data.transaction

import org.springframework.stereotype.Repository
import ru.telegram.bot.adapter.dto.budget.TransactionRs
import ru.telegram.bot.adapter.service.TransactionService
import ru.telegram.bot.adapter.strategy.dto.TransactionItem
import ru.telegram.bot.adapter.utils.Constants.Transaction.DATE_FORMAT
import ru.telegram.bot.adapter.utils.Constants.Transaction.UNKNOWN_CATEGORY
import ru.telegram.bot.adapter.utils.formatDate
import ru.telegram.bot.adapter.utils.formatMoney

@Repository
class ShowTransactionsRepository(
    private val transactionService: TransactionService,
    private val categoryRepository: SelectCategoryRepository,
) {
    fun findOwnedTransaction(chatId: Long, displayId: Long): TransactionRs? =
        transactionService.getUserTransactionByDisplayId(chatId, displayId)

    internal fun toItems(transactions: List<TransactionRs>): List<TransactionItem> {
        val categoryNamesByType = transactions.map { it.type }.distinct()
            .associateWith(categoryRepository::getCategoryNames)

        return transactions.map { tx ->
            TransactionItem(
                displayId = tx.displayId,
                formattedDate = tx.createdAt.formatDate(DATE_FORMAT),
                category = categoryNamesByType.getValue(tx.type)[tx.category] ?: UNKNOWN_CATEGORY,
                type = tx.type,
                amount = tx.amount.formatMoney(),
                comment = tx.comment
            )
        }
    }

}
