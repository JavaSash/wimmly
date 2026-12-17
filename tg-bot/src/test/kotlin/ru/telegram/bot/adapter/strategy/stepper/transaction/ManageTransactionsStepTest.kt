package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.whenever
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.formChatContext
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.strategy.StepContext
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID

@ExtendWith(MockitoExtension::class)
class ManageTransactionsStepTest {
    @Mock
    lateinit var repository: ChatContextRepository
    @Test
    fun `search menu should wait for a filter or find action`() {
        assertNull(ManageTransactionsStep(repository).getNextStep(CHAT_ID))
    }

    @Test
    fun `edit returns to its origin without reopening technical steps`() {
        val user = formChatContext()
        whenever(repository.getUser(CHAT_ID)).thenReturn(user)
        val errors = ErrorService(repository)
        val steps = StepContext(listOf(TransactionCardStep(repository, errors), EditTransactionStep(repository, errors)))

        assertNull(steps.prev(CHAT_ID, StepCode.EDIT_TRANSACTION))
        user.prevStep = StepCode.SEARCH_RESULTS.name
        assertEquals(StepCode.SEARCH_RESULTS, steps.prev(CHAT_ID, StepCode.EDIT_TRANSACTION))
        user.prevStep = StepCode.MAIN_MENU.name
        assertEquals(StepCode.MENU, steps.prev(CHAT_ID, StepCode.EDIT_TRANSACTION))
        for (origin in listOf(StepCode.CREATE_TRANSACTION, StepCode.REMOVE_TRANSACTION)) {
            user.prevStep = origin.name
            assertEquals(StepCode.MENU, steps.prev(CHAT_ID, StepCode.TRANSACTION_CARD))
            assertNull(steps.prev(CHAT_ID, StepCode.EDIT_TRANSACTION))
        }
    }
}
