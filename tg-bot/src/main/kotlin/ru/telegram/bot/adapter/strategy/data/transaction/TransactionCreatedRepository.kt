package ru.telegram.bot.adapter.strategy.data.transaction

import org.springframework.stereotype.Repository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.service.TransactionService
import ru.telegram.bot.adapter.strategy.data.common.AbstractRepository
import ru.telegram.bot.adapter.strategy.dto.TransactionItem
import ru.telegram.bot.adapter.strategy.message.transaction.CreateTransactionMessage

@Repository
class TransactionCreatedRepository(
    private val searchRepository: SearchContextRepository,
    private val transactionService: TransactionService,
    private val createMessage: CreateTransactionMessage
) : AbstractRepository<TransactionItem>() {
    override fun getData(chatId: Long): TransactionItem {
        val displayId = requireNotNull(searchRepository.findById(chatId)?.trxId)
        return createMessage.toItem(requireNotNull(transactionService.getUserTransactionByDisplayId(chatId, displayId)))
    }
}
