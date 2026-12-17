package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.TestConstants.Tx.TRX_ID
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.service.DeleteTransactionContextService
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.service.TransactionService

@ExtendWith(MockitoExtension::class)
class RemoveTransactionStepTest {
    @Mock lateinit var deletion: DeleteTransactionContextService
    @Mock lateinit var transactions: TransactionService
    @Mock lateinit var errors: ErrorService
    @InjectMocks lateinit var step: RemoveTransactionStep

    @Test
    fun `removes the confirmed record exactly once and publishes the success step`() {
        whenever(deletion.finish(CHAT_ID, confirmed = true)).thenReturn(TRX_ID, null)
        whenever(errors.resolveNextStep(CHAT_ID, StepCode.TRANSACTION_REMOVED)).thenReturn(StepCode.TRANSACTION_REMOVED)

        val first = step.getNextStep(CHAT_ID)
        val repeated = step.getNextStep(CHAT_ID)

        assertAll(
            { assertEquals(StepCode.TRANSACTION_REMOVED, first) },
            { assertNull(repeated) },
            { verify(transactions).removeTransaction(CHAT_ID, TRX_ID) }
        )
    }

    @Test
    fun `does not remove anything without a confirmed selection`() {
        whenever(deletion.finish(CHAT_ID, confirmed = true)).thenReturn(null)

        assertAll(
            { assertNull(step.getNextStep(CHAT_ID)) },
            { verifyNoInteractions(transactions, errors) }
        )
    }

    @Test
    fun `backend failure is reported and routes to the error screen`() {
        whenever(deletion.finish(CHAT_ID, confirmed = true)).thenReturn(TRX_ID)
        whenever(transactions.removeTransaction(CHAT_ID, TRX_ID)).thenThrow(IllegalStateException("Backend unavailable"))
        whenever(errors.resolveNextStep(CHAT_ID, StepCode.TRANSACTION_REMOVED)).thenReturn(StepCode.ERROR)

        val result = step.getNextStep(CHAT_ID)

        assertAll(
            { assertEquals(StepCode.ERROR, result) },
            { verify(errors).logError(eq(CHAT_ID), any<ValidationException>(), eq("IllegalStateException"), eq(StepCode.MENU)) }
        )
    }
}
