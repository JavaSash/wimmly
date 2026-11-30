package ru.telegram.bot.adapter.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import ru.telegram.bot.adapter.TestConstants.Tx.AMOUNT_100
import ru.telegram.bot.adapter.client.TransactionClient
import ru.telegram.bot.adapter.dto.budget.TransactionRq
import ru.telegram.bot.adapter.formTransactionDraft
import ru.telegram.bot.adapter.formTransactionRs

@ExtendWith(MockitoExtension::class)
class TransactionServiceTest {
    @Mock
    private lateinit var client: TransactionClient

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
}
