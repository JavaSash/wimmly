package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.TransactionDraftRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.service.TransactionService
import ru.telegram.bot.adapter.strategy.stepper.common.Step

@Component
class CreateTransactionStep(
    private val transactionDraftRepository: TransactionDraftRepository,
    private val txService: TransactionService,
    private val searchContextRepository: SearchContextRepository
) : Step {
    override fun getNextStep(chatId: Long): StepCode {
        val draft = requireNotNull(transactionDraftRepository.getTransactionDraft(chatId))
        val transaction = txService.addTransaction(draft)
        searchContextRepository.updateTrxId(chatId, transaction.displayId)
        return StepCode.TRANSACTION_CREATED
    }
}
