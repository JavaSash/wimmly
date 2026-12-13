package ru.telegram.bot.adapter.strategy.logic.transaction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.*
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.SearchDeleteState
import ru.telegram.bot.adapter.dto.SearchDeleteStateCodec
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.formChatContext
import ru.telegram.bot.adapter.formTransactionRs
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.service.SearchCardDeletionService
import ru.telegram.bot.adapter.service.TransactionService
import ru.telegram.bot.adapter.strategy.data.transaction.ShowTransactionsRepository
import ru.telegram.bot.adapter.strategy.stepper.transaction.AskDeleteTransactionStep

class DeleteTransactionChooserTest {
    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `only confirmed deletion removes owned record and repeated callback is rejected`(confirmed: Boolean) {
        val repository = mock<ChatContextRepository>()
        val transactions = mock<ShowTransactionsRepository>()
        val service = mock<TransactionService>()
        val deletion = SearchCardDeletionService(repository, transactions, service)
        val step = AskDeleteTransactionStep(repository)
        val source = StepCode.ASK_DELETE_TRANSACTION
        val record = formTransactionRs()
        val flow = SearchDeleteStateCodec.encode(SearchDeleteState(3, record.displayId))
        val user = formChatContext(flow).apply {
            stepCode = source.name
            text = "pending"
        }
        whenever(repository.getUser(CHAT_ID)).thenReturn(user)
        whenever(transactions.findOwnedTransaction(CHAT_ID, record.displayId)).thenReturn(record)
        whenever(repository.updateReservedFlow(eq(CHAT_ID), eq(source), eq("pending"), any())).thenAnswer {
            user.flowContext = it.getArgument(3)
            true
        }

        val result = deletion.process(CHAT_ID, "pending", confirmed)
        if (confirmed) {
            assertEquals(ExecuteStatus.FINAL, result)
            assertEquals(StepCode.SEARCH_RESULTS, step.getNextStep(CHAT_ID))
        } else {
            assertEquals(ExecuteStatus.BACK, result)
            assertEquals(StepCode.TRANSACTION_CARD, step.getPrevStep(CHAT_ID))
        }
        user.text = "new"
        assertEquals(ExecuteStatus.NOTHING, deletion.process(CHAT_ID, "pending", true))
        verify(service, times(if (confirmed) 1 else 0)).removeTransaction(CHAT_ID, record.displayId)
    }
}
