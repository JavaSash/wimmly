package ru.telegram.bot.adapter.service

import feign.FeignException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.verify
import org.mockito.kotlin.times
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import ru.telegram.bot.adapter.TestConstants.Tx.AMOUNT_100
import ru.telegram.bot.adapter.client.TransactionClient
import ru.telegram.bot.adapter.dto.budget.TransactionRq
import ru.telegram.bot.adapter.formTransactionDraft
import ru.telegram.bot.adapter.formTransactionRs
import java.time.Instant
import java.util.UUID

@ExtendWith(MockitoExtension::class)
class TransactionServiceTest {
    companion object {
        private val TRANSACTION_ID = UUID.fromString("12345678-1234-1234-1234-123456789abc")
        private val ORIGINAL_DATE = Instant.parse("2025-03-04T12:34:56.123456Z")
    }

    @Mock
    private lateinit var client: TransactionClient

    @Mock
    private lateinit var notFound: FeignException.NotFound

    @ParameterizedTest
    @CsvSource("INCOME, SALARY", "EXPENSE, FOOD")
    fun `creating a transaction sends the category code and original comment to budget`(type: String, code: String) {
        val draft = formTransactionDraft(type).copy(category = code, amount = AMOUNT_100, comment = "Lunch <menu>")
        val request = TransactionRq(type = type, userId = draft.chatId.toString(), category = code, amount = AMOUNT_100, comment = draft.comment, date = draft.date)
        val saved = formTransactionRs(type = type, category = code).copy(comment = draft.comment)
        whenever(client.addTransaction(request)).thenReturn(saved)

        val result = TransactionService(client).addTransaction(draft)

        assertAll(
            { verify(client).addTransaction(request) },
            { assertEquals(saved, result) }
        )
    }

    @ParameterizedTest
    @CsvSource("INCOME, SALARY, 'Salary <bonus>'", "EXPENSE, FOOD, 'Lunch <menu>'", "INCOME, SAVINGS,", "EXPENSE, HOME,")
    fun `updating sends the UUID and all draft fields including exact date and nullable comment`(type: String, code: String, comment: String?) {
        val draft = formTransactionDraft(type).copy(category = code, amount = AMOUNT_100, comment = comment, date = ORIGINAL_DATE)
        val request = TransactionRq(
            type = type, userId = draft.chatId.toString(), category = code,
            amount = AMOUNT_100, comment = comment, date = ORIGINAL_DATE
        )
        val saved = formTransactionRs(type = type, category = code).copy(
            id = TRANSACTION_ID, amount = draft.amount!!, comment = comment, createdAt = ORIGINAL_DATE
        )
        whenever(client.updateTransaction(TRANSACTION_ID, request)).thenReturn(saved)

        val result = TransactionService(client).updateTransaction(TRANSACTION_ID, draft)

        assertAll(
            { assertEquals(saved, result) },
            { verify(client).updateTransaction(TRANSACTION_ID, request) },
            { verifyNoMoreInteractions(client) }
        )
    }

    @Test
    fun `repeated confirmation updates the same UUID without creating a transaction`() {
        val draft = formTransactionDraft().copy(category = "FOOD", amount = AMOUNT_100, date = ORIGINAL_DATE)
        val request = TransactionRq(
            type = draft.type!!, userId = draft.chatId.toString(), category = draft.category!!,
            amount = AMOUNT_100, comment = null, date = ORIGINAL_DATE
        )
        val saved = formTransactionRs().copy(id = TRANSACTION_ID, comment = null, createdAt = ORIGINAL_DATE)
        whenever(client.updateTransaction(TRANSACTION_ID, request)).thenReturn(saved)
        val service = TransactionService(client)

        val firstResult = service.updateTransaction(TRANSACTION_ID, draft)
        val secondResult = service.updateTransaction(TRANSACTION_ID, draft)

        assertAll(
            { assertEquals(saved, firstResult) },
            { assertEquals(saved, secondResult) },
            { verify(client, times(2)).updateTransaction(TRANSACTION_ID, request) },
            { verifyNoMoreInteractions(client) }
        )
    }

    @Test
    fun `missing transaction error is propagated to the edit dialogue`() {
        val draft = formTransactionDraft().copy(category = "FOOD", amount = AMOUNT_100, date = ORIGINAL_DATE)
        val request = TransactionRq(
            type = draft.type!!, userId = draft.chatId.toString(), category = draft.category!!,
            amount = AMOUNT_100, comment = null, date = ORIGINAL_DATE
        )
        whenever(client.updateTransaction(TRANSACTION_ID, request)).thenThrow(notFound)

        val error = assertThrows<FeignException.NotFound> {
            TransactionService(client).updateTransaction(TRANSACTION_ID, draft)
        }

        assertAll(
            { assertSame(notFound, error) },
            { verify(client).updateTransaction(TRANSACTION_ID, request) },
            { verifyNoMoreInteractions(client) }
        )
    }

    @Test
    fun `failed update keeps draft values available for a successful retry`() {
        val draft = formTransactionDraft().copy(category = "FOOD", amount = AMOUNT_100, comment = "Retry", date = ORIGINAL_DATE)
        val originalDraft = draft.copy()
        val request = TransactionRq(
            type = draft.type!!, userId = draft.chatId.toString(), category = draft.category!!,
            amount = AMOUNT_100, comment = draft.comment, date = ORIGINAL_DATE
        )
        val failure = IllegalStateException("Budget unavailable")
        val saved = formTransactionRs().copy(id = TRANSACTION_ID, comment = draft.comment, createdAt = ORIGINAL_DATE)
        whenever(client.updateTransaction(TRANSACTION_ID, request)).thenThrow(failure).thenReturn(saved)
        val service = TransactionService(client)

        val error = assertThrows<IllegalStateException> { service.updateTransaction(TRANSACTION_ID, draft) }
        val draftAfterFailure = draft.copy()
        val result = service.updateTransaction(TRANSACTION_ID, draft)

        assertAll(
            { assertSame(failure, error) },
            { assertEquals(originalDraft, draftAfterFailure) },
            { assertEquals(originalDraft, draft) },
            { assertEquals(saved, result) },
            { verify(client, times(2)).updateTransaction(TRANSACTION_ID, request) },
            { verifyNoMoreInteractions(client) }
        )
    }
}
