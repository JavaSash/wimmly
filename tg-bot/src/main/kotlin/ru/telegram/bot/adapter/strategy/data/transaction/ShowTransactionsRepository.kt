package ru.telegram.bot.adapter.strategy.data.transaction

import mu.KLogging
import org.springframework.stereotype.Repository
import ru.telegram.bot.adapter.dto.budget.TransactionRs
import ru.telegram.bot.adapter.dto.budget.TransactionSearchRq
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.service.TransactionService
import ru.telegram.bot.adapter.strategy.data.common.AbstractRepository
import ru.telegram.bot.adapter.strategy.dto.ShowTransactionsDto
import ru.telegram.bot.adapter.strategy.dto.TransactionItem
import ru.telegram.bot.adapter.utils.Constants.Transaction.DATE_FORMAT
import ru.telegram.bot.adapter.utils.Constants.Transaction.UNKNOWN_CATEGORY
import ru.telegram.bot.adapter.utils.formatDate
import ru.telegram.bot.adapter.utils.formatMoney

/**
 * Data provider for transactions view
 * Should extend from AbstractRepository to work with MessageContext<T : DataModel>
 * T should extend from DataModel
 */
@Repository
class ShowTransactionsRepository(
    private val transactionService: TransactionService,
    private val searchContextRepository: SearchContextRepository,
    private val chatContextRepository: ChatContextRepository,
    private val categoryRepository: SelectCategoryRepository,
) : AbstractRepository<ShowTransactionsDto>() {
    companion object : KLogging()

    override fun getData(chatId: Long): ShowTransactionsDto {
        logger.info { "$$$ ShowTransactionsRepository.getData for chatId=$chatId" }
        val searchCtx = searchContextRepository.findById(chatId)!!
        val flowCtx = chatContextRepository.getUser(chatId)!!.flowContext
        val flow = StepCode.entries.firstOrNull { it.name == flowCtx }
        logger.debug { "$$$ [ShowTransactionsRepository] found search context: $searchCtx for flow: $flowCtx" }

        val transactions: List<TransactionRs> = when (flow) {
            StepCode.MANAGE_TRANSACTIONS -> {
                transactionService.getTransactionsWithFilters(
                    rq = TransactionSearchRq(
                        type = searchCtx.type,
                        userId = chatId.toString(),
                        category = searchCtx.category,
                        limit = 10,
                        displayId = null,
                        from = searchCtx.dateFrom,
                        toExclusive = searchCtx.dateTo
                    )
                )
            }

            StepCode.DELETE_TRANSACTION -> {
                transactionService.getUserTransactionByDisplayId(chatId, searchCtx.trxId!!)
                    ?.let { listOf(it) }
                    ?: emptyList()
            }

            else -> {
                logger.error { "$$$ Not supported flow: $flowCtx for ShowTransactions Step" }
                emptyList()
            }
        }
        logger.debug { "$$$ [ShowTransactionsRepository] found transactions from budget: $transactions" }

        return ShowTransactionsDto(toItems(transactions), flow)
    }

    fun findOwnedTransaction(chatId: Long, displayId: Long): TransactionRs? =
        transactionService.getUserTransactionByDisplayId(chatId, displayId)
            ?.takeIf { it.userId == chatId.toString() && it.displayId == displayId }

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
