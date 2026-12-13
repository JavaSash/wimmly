package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.Test
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.whenever
import org.mockito.Mock
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.SearchDeleteState
import ru.telegram.bot.adapter.dto.SearchDeleteStateCodec
import ru.telegram.bot.adapter.formChatContext
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID

@ExtendWith(MockitoExtension::class)
class DeleteTransactionStepTest {
    @Mock lateinit var repository: ChatContextRepository

    @Test
    fun `old card shows transaction and search card asks for confirmation`() {
        val step = TransactionCardStep(repository, ErrorService(repository))
        val deletion = SearchDeleteStateCodec.encode(SearchDeleteState(2, 17))
        whenever(repository.getUser(CHAT_ID)).thenReturn(
            formChatContext(StepCode.DELETE_TRANSACTION.name), formChatContext(deletion)
        )
        assertEquals(StepCode.SHOW_TRANSACTIONS, step.getNextStep(CHAT_ID))
        assertEquals(StepCode.ASK_DELETE_TRANSACTION, step.getNextStep(CHAT_ID))
    }
}
