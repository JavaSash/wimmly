package ru.telegram.bot.adapter.strategy.data.transaction

import org.springframework.stereotype.Repository
import ru.telegram.bot.adapter.service.EditTransactionDraftService
import ru.telegram.bot.adapter.strategy.data.common.AbstractRepository
import ru.telegram.bot.adapter.strategy.dto.TransactionItem
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage

@Repository
class EditTransactionRepository(
    private val draftService: EditTransactionDraftService,
    private val editMessage: EditTransactionMessage
) : AbstractRepository<TransactionItem>() {
    override fun getData(chatId: Long): TransactionItem? =
        draftService.currentTransaction(chatId)?.let(editMessage::toItem)
}
