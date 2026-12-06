package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.*
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.formSearchContext
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.service.TransactionService

@ExtendWith(MockitoExtension::class)
class RemoveTransactionStepTest {
    @Mock lateinit var searchContextRepository: SearchContextRepository
    @Mock lateinit var transactionService: TransactionService
    @Mock lateinit var errorService: ErrorService
    @InjectMocks lateinit var step: RemoveTransactionStep

    @Test
    fun `confirmed successful deletion can show success`() {
        val context = formSearchContext()
        whenever(searchContextRepository.findById(CHAT_ID)).thenReturn(context)
        whenever(errorService.resolveNextStep(CHAT_ID, StepCode.TRANSACTION_REMOVED)).thenReturn(StepCode.TRANSACTION_REMOVED)

        val next = step.getNextStep(CHAT_ID)

        assertAll(
            { assertEquals(StepCode.TRANSACTION_REMOVED, next) },
            { verify(transactionService).removeTransaction(CHAT_ID, context.trxId!!) },
            { verify(errorService, never()).logError(any(), any(), anyOrNull(), any()) }
        )
    }

    @Test
    fun `service failure goes through error flow without confirming success`() {
        val context = formSearchContext()
        whenever(searchContextRepository.findById(CHAT_ID)).thenReturn(context)
        whenever(transactionService.removeTransaction(CHAT_ID, context.trxId!!)).thenThrow(IllegalStateException("budget unavailable"))
        whenever(errorService.resolveNextStep(CHAT_ID, StepCode.TRANSACTION_REMOVED)).thenReturn(StepCode.ERROR)

        assertEquals(StepCode.ERROR, step.getNextStep(CHAT_ID))
        verify(errorService).logError(eq(CHAT_ID), any<ValidationException>(), anyOrNull(), eq(StepCode.MENU))
    }

    @Test
    fun `missing search context does not attempt deletion`() {
        whenever(errorService.resolveNextStep(CHAT_ID, StepCode.TRANSACTION_REMOVED)).thenReturn(StepCode.ERROR)

        assertEquals(StepCode.ERROR, step.getNextStep(CHAT_ID))
        assertAll(
            { verifyNoInteractions(transactionService) },
            { verify(errorService).logError(eq(CHAT_ID), any<ValidationException>(), anyOrNull(), eq(StepCode.MENU)) }
        )
    }

    @Test
    fun `missing record number does not attempt deletion`() {
        whenever(searchContextRepository.findById(CHAT_ID)).thenReturn(formSearchContext().copy(trxId = null))
        whenever(errorService.resolveNextStep(CHAT_ID, StepCode.TRANSACTION_REMOVED)).thenReturn(StepCode.ERROR)

        assertEquals(StepCode.ERROR, step.getNextStep(CHAT_ID))
        assertAll(
            { verifyNoInteractions(transactionService) },
            { verify(errorService).logError(eq(CHAT_ID), any<ValidationException>(), anyOrNull(), eq(StepCode.MENU)) }
        )
    }
}
