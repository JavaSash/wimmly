package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.*
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.formTransactionDraft
import ru.telegram.bot.adapter.formTransactionRs
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.repository.TransactionDraftRepository
import ru.telegram.bot.adapter.service.TransactionService

@ExtendWith(MockitoExtension::class)
class CreateTransactionStepTest {
    @Mock lateinit var transactionDraftRepository: TransactionDraftRepository
    @Mock lateinit var txService: TransactionService
    @Mock lateinit var searchContextRepository: SearchContextRepository
    @InjectMocks lateinit var step: CreateTransactionStep

    @Test
    fun `successful creation selects the saved record for the confirmation card`() {
        val draft = formTransactionDraft()
        val saved = formTransactionRs().copy(displayId = 42L)
        whenever(transactionDraftRepository.getTransactionDraft(CHAT_ID)).thenReturn(draft)
        whenever(txService.addTransaction(draft)).thenReturn(saved)

        val next = step.getNextStep(CHAT_ID)

        assertAll(
            { assertEquals(StepCode.TRANSACTION_CREATED, next) },
            { inOrder(txService, searchContextRepository) { verify(txService).addTransaction(draft); verify(searchContextRepository).updateTrxId(CHAT_ID, saved.displayId) } }
        )
    }

    @Test
    fun `failed creation does not select a record or return a confirmation step`() {
        val draft = formTransactionDraft()
        whenever(transactionDraftRepository.getTransactionDraft(CHAT_ID)).thenReturn(draft)
        whenever(txService.addTransaction(draft)).thenThrow(IllegalStateException("budget unavailable"))

        assertThrows<IllegalStateException> { step.getNextStep(CHAT_ID) }
        verifyNoInteractions(searchContextRepository)
    }

    @Test
    fun `missing draft cannot create a transaction`() {
        assertThrows<IllegalArgumentException> { step.getNextStep(CHAT_ID) }
        verifyNoInteractions(txService, searchContextRepository)
    }
}
