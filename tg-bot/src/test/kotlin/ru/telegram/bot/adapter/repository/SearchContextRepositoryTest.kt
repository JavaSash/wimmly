package ru.telegram.bot.adapter.repository

import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import ru.telegram.bot.adapter.DbBasicTest
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.SearchFilterAction
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.formCallbackQuery
import ru.telegram.bot.adapter.formMessage
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.strategy.logic.transaction.EnterSearchPeriodChooser
import ru.telegram.bot.adapter.strategy.logic.transaction.ManageTransactionsChooser
import ru.telegram.bot.adapter.strategy.stepper.common.ErrorStep
import ru.telegram.bot.adapter.strategy.stepper.transaction.EnterSearchPeriodStep
import ru.telegram.bot.adapter.strategy.stepper.transaction.ManageTransactionsStep
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.TestConstants.Tx.SALARY_CATEGORY
import ru.telegram.bot.adapter.TestConstants.Tx.TRX_ID
import ru.telegram.bot.adapter.utils.Constants.Transaction.INCOME
import java.time.Instant

class SearchContextRepositoryTest: DbBasicTest() {

    companion object {
        private val FROM = Instant.parse("2026-11-10T00:00:00Z")
        private val TO_EXCLUSIVE = Instant.parse("2026-11-13T00:00:00Z")
    }

    @BeforeEach
    fun setUp() {
        chatCtxRepo.createUser(CHAT_ID)
    }

    @Test
    fun `should create search context`() {
        val ctx = searchCtxRepo.createSearchContext(CHAT_ID)

        assertAll(
            { assertEquals(CHAT_ID, ctx.chatId) },
            { assertNull(ctx.type) },
            { assertNull(ctx.category) },
            { assertNull(ctx.trxId) },
        )
    }

    @Test
    fun `findById should return null when context does not exist`() {
        assertNull(searchCtxRepo.findById(999))
    }

    @Test
    fun `findById should return context`() {
        searchCtxRepo.createSearchContext(CHAT_ID)

        val ctx = searchCtxRepo.findById(CHAT_ID)

        assertAll(
            { assertNotNull(ctx) },
            { assertEquals(CHAT_ID, ctx!!.chatId) }
        )
    }

    @Test
    fun `should update transaction type`() {
        searchCtxRepo.createSearchContext(CHAT_ID)

        searchCtxRepo.updateTransactionType(CHAT_ID, INCOME)

        val ctx = searchCtxRepo.findById(CHAT_ID)!!

        assertAll(
            { assertEquals(CHAT_ID, ctx.chatId) },
            { assertEquals(INCOME, ctx.type) }
        )
    }

    @Test
    fun `should update category`() {
        val category = SALARY_CATEGORY
        searchCtxRepo.createSearchContext(CHAT_ID)

        searchCtxRepo.updateCategory(CHAT_ID, category)

        val ctx = searchCtxRepo.findById(CHAT_ID)!!

        assertAll(
            { assertEquals(CHAT_ID, ctx.chatId) },
            { assertEquals(category, ctx.category) }
        )
    }

    @Test
    fun `should update transaction id`() {
        searchCtxRepo.createSearchContext(CHAT_ID)

        searchCtxRepo.updateTrxId(CHAT_ID, TRX_ID)

        val ctx = searchCtxRepo.findById(CHAT_ID)!!

        assertAll(
            { assertEquals(CHAT_ID, ctx.chatId) },
            { assertEquals(TRX_ID, ctx.trxId) }
        )
    }

    @Test
    fun `should clear dialog state`() {
        searchCtxRepo.createSearchContext(CHAT_ID)

        searchCtxRepo.updateTransactionType(CHAT_ID, INCOME)
        searchCtxRepo.updateCategory(CHAT_ID, SALARY_CATEGORY)
        searchCtxRepo.updateTrxId(CHAT_ID, TRX_ID)
        searchCtxRepo.updatePeriod(chatId = CHAT_ID, from = FROM, toExclusive = TO_EXCLUSIVE)

        searchCtxRepo.clearDialogState(CHAT_ID)

        val ctx = searchCtxRepo.findById(CHAT_ID)!!

        assertAll(
            { assertNull(ctx.type) },
            { assertNull(ctx.category) },
            { assertNull(ctx.trxId) },
            { assertNull(ctx.dateFrom) },
            { assertNull(ctx.dateTo) }
        )
    }

    @Test
    fun `search actions should keep filters independent and find only on request`() {
        searchCtxRepo.createSearchContext(CHAT_ID)
        searchCtxRepo.updateTransactionType(CHAT_ID, INCOME)
        searchCtxRepo.updateCategory(CHAT_ID, SALARY_CATEGORY)
        searchCtxRepo.updatePeriod(chatId = CHAT_ID, from = FROM, toExclusive = TO_EXCLUSIVE)
        val steps = mutableListOf<StepCode?>()
        val chooser = ManageTransactionsChooser(chatCtxRepo, searchCtxRepo)
        val step = ManageTransactionsStep(chatCtxRepo)
        chatCtxRepo.updateUserStep(CHAT_ID, StepCode.MANAGE_TRANSACTIONS)
        chatCtxRepo.updateText(CHAT_ID, "pending")

        fun choose(action: SearchFilterAction) {
            val status = chooser.executeGuarded(CHAT_ID, formCallbackQuery(action.callbackData), "pending")
            assertEquals(ExecuteStatus.FINAL, status)
            steps.add(step.getNextStep(CHAT_ID))
        }

        choose(SearchFilterAction.RESET_CATEGORY)
        val periodOnly = searchCtxRepo.findById(CHAT_ID)!!
        choose(SearchFilterAction.FIND)
        choose(SearchFilterAction.CATEGORY)
        searchCtxRepo.updateTransactionType(CHAT_ID, INCOME)
        searchCtxRepo.updateCategory(CHAT_ID, SALARY_CATEGORY)
        choose(SearchFilterAction.RESET_PERIOD)
        val categoryOnly = searchCtxRepo.findById(CHAT_ID)!!
        choose(SearchFilterAction.PERIOD)

        assertAll(
            { assertNull(periodOnly.type) },
            { assertNull(periodOnly.category) },
            { assertEquals(FROM, periodOnly.dateFrom) },
            { assertEquals(TO_EXCLUSIVE, periodOnly.dateTo) },
            { assertEquals(INCOME, categoryOnly.type) },
            { assertEquals(SALARY_CATEGORY, categoryOnly.category) },
            { assertNull(categoryOnly.dateFrom) },
            { assertNull(categoryOnly.dateTo) },
            {
                assertEquals(
                    listOf(StepCode.MANAGE_TRANSACTIONS, StepCode.SEARCH_RESULTS, StepCode.ASK_TRANSACTION_TYPE,
                        StepCode.MANAGE_TRANSACTIONS, StepCode.ENTER_SEARCH_PERIOD),
                    steps
                )
            }
        )
    }

    @Test
    fun `period should accept unpadded dates on the Unix epoch boundary`() {
        searchCtxRepo.createSearchContext(CHAT_ID)
        val chooser = EnterSearchPeriodChooser(searchCtxRepo, ErrorService(chatCtxRepo))

        chooser.execute(CHAT_ID, formMessage("1.1.1970 - 01.1.1970"))

        val period = searchCtxRepo.findById(CHAT_ID)!!
        assertAll(
            { assertEquals(Instant.EPOCH, period.dateFrom) },
            { assertEquals(Instant.parse("1970-01-02T00:00:00Z"), period.dateTo) },
            { assertNull(chatCtxRepo.getUser(CHAT_ID)?.errorMsg) }
        )
    }

    @Test
    fun `period entry should retry invalid dates and accept the same day without changing category`() {
        searchCtxRepo.createSearchContext(CHAT_ID)
        searchCtxRepo.updateTransactionType(CHAT_ID, INCOME)
        searchCtxRepo.updateCategory(CHAT_ID, SALARY_CATEGORY)
        val errorService = ErrorService(chatCtxRepo)
        val chooser = EnterSearchPeriodChooser(searchCtxRepo, errorService)
        val step = EnterSearchPeriodStep(searchCtxRepo, errorService)
        val errorStep = ErrorStep(errorService)

        chooser.execute(CHAT_ID, formMessage("31.02.2026 - 01.03.2026"))
        val invalidStart = searchCtxRepo.findById(CHAT_ID)!!
        assertAll(
            { assertNull(invalidStart.dateFrom) },
            { assertEquals("Введите корректную дату в формате ДД.ММ.ГГГГ или Д.М.ГГГГ", chatCtxRepo.getUser(CHAT_ID)?.errorMsg) },
            { assertEquals(StepCode.ERROR, step.getNextStep(CHAT_ID)) }
        )
        assertEquals(StepCode.ENTER_SEARCH_PERIOD, errorStep.getNextStep(CHAT_ID))

        chooser.execute(CHAT_ID, formMessage("10.11.2026 - 09.11.2026"))
        val invalidEnd = searchCtxRepo.findById(CHAT_ID)!!
        assertAll(
            { assertNull(invalidEnd.dateFrom) },
            { assertNull(invalidEnd.dateTo) },
            { assertEquals("Конечная дата не может быть раньше начальной", chatCtxRepo.getUser(CHAT_ID)?.errorMsg) },
            { assertEquals(StepCode.ERROR, step.getNextStep(CHAT_ID)) }
        )
        assertEquals(StepCode.ENTER_SEARCH_PERIOD, errorStep.getNextStep(CHAT_ID))

        chooser.execute(CHAT_ID, formMessage("10.11.2026 - 10.11.2026"))
        val complete = searchCtxRepo.findById(CHAT_ID)!!
        assertAll(
            { assertEquals(FROM, complete.dateFrom) },
            { assertEquals(Instant.parse("2026-11-11T00:00:00Z"), complete.dateTo) },
            { assertEquals(INCOME, complete.type) },
            { assertEquals(SALARY_CATEGORY, complete.category) },
            { assertEquals(StepCode.MANAGE_TRANSACTIONS, step.getNextStep(CHAT_ID)) }
        )
    }
}