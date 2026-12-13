package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import ru.telegram.bot.adapter.dto.EditTransactionState
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.SearchDeleteState
import ru.telegram.bot.adapter.dto.SearchDeleteStateCodec
import ru.telegram.bot.adapter.formChatContext
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.strategy.StepContext
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID

class ManageTransactionsStepTest {
    @Test
    fun `search menu should wait for a filter or find action`() {
        assertNull(ManageTransactionsStep(mock()).getNextStep(CHAT_ID))
    }

    @Test
    fun `legacy search state permits back while technical and unrelated origins never execute`() {
        val repository = mock<ChatContextRepository>()
        val user = formChatContext()
        whenever(repository.getUser(CHAT_ID)).thenReturn(user)
        val steps = StepContext(listOf(
            TransactionCardStep(repository, ErrorService(repository)),
            EditTransactionStep(repository),
            AskDeleteTransactionStep(repository)
        ))
        assertNull(steps.prev(CHAT_ID, StepCode.EDIT_TRANSACTION))
        assertNull(steps.prev(CHAT_ID, StepCode.ASK_DELETE_TRANSACTION))
        user.flowContext = EditTransactionState(searchPage = 2).encode()
        assertEquals(StepCode.SEARCH_RESULTS, steps.prev(CHAT_ID, StepCode.EDIT_TRANSACTION))
        user.flowContext = SearchDeleteStateCodec.encode(SearchDeleteState(2, 1))
        assertEquals(StepCode.TRANSACTION_CARD, steps.prev(CHAT_ID, StepCode.ASK_DELETE_TRANSACTION))
        for (origin in listOf("CREATE_TRANSACTION", "REMOVE_TRANSACTION", "INVALID", "MAIN_MENU")) {
            user.prevStep = origin
            assertEquals(StepCode.MENU, steps.prev(CHAT_ID, StepCode.TRANSACTION_CARD))
            assertNull(steps.prev(CHAT_ID, StepCode.ASK_DELETE_TRANSACTION))
            user.flowContext = EditTransactionState(searchPage = 2).encode()
            assertNull(steps.prev(CHAT_ID, StepCode.EDIT_TRANSACTION))
            user.flowContext = SearchDeleteStateCodec.encode(SearchDeleteState(2, 1))
        }
    }
}
