package ru.telegram.bot.adapter.strategy.data.transaction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.TestConstants.Tx.AMOUNT_100
import ru.telegram.bot.adapter.TestConstants.Tx.FOOD_CATEGORY
import ru.telegram.bot.adapter.TestConstants.Tx.SALARY_CATEGORY
import ru.telegram.bot.adapter.formTransactionDraft
import ru.telegram.bot.adapter.repository.TransactionDraftRepository
import ru.telegram.bot.adapter.utils.formatMoney

@ExtendWith(MockitoExtension::class)
class TransactionBuilderRepositoryTest {
    @Mock
    private lateinit var draftRepository: TransactionDraftRepository

    @Mock
    private lateinit var categoryRepository: SelectCategoryRepository

    @ParameterizedTest
    @CsvSource(
        "INCOME, SALARY, Зарплата",
        "EXPENSE, FOOD, Еда",
        "EXPENSE, LEGACY, Неизвестная категория"
    )
    fun `preview resolves category by type without writing to the draft`(type: String, code: String, name: String) {
        val draft = formTransactionDraft(type).copy(category = code, amount = AMOUNT_100, comment = "Lunch & tea")
        val names = if (type == "INCOME") mapOf(SALARY_CATEGORY to "Зарплата") else mapOf(FOOD_CATEGORY to "Еда")
        whenever(draftRepository.getTransactionDraft(CHAT_ID)).thenReturn(draft)
        whenever(categoryRepository.getCategoryNames(type)).thenReturn(names)
        val repository = TransactionBuilderRepository(draftRepository, categoryRepository)

        val preview = repository.getData(CHAT_ID)

        assertAll(
            { assertEquals(name, preview.category) },
            { assertEquals(AMOUNT_100.formatMoney(), preview.amount) },
            { assertEquals(draft.comment, preview.comment) },
            { verifyNoMoreInteractions(draftRepository) }
        )
    }
}
