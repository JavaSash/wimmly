package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.whenever
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.formChatContext
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.service.DeleteTransactionContextService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.kotlin.verify

@ExtendWith(MockitoExtension::class)
class AskDeleteTransactionStepTest {
    @Mock
    lateinit var chatContextRepository: ChatContextRepository

    @Mock
    lateinit var deleteContext: DeleteTransactionContextService

    private lateinit var askDeleteTransactionStep: AskDeleteTransactionStep

    private val chatId = CHAT_ID

    @BeforeEach
    fun setup() {
        askDeleteTransactionStep = AskDeleteTransactionStep(chatContextRepository, deleteContext)
    }

    @Test
    fun `getNextStep should return REMOVE_TRANSACTION when user accept is true`() {
        val user = formChatContext(flowContext = StepCode.DELETE_TRANSACTION.name, accept = true)
        whenever(chatContextRepository.getUser(chatId)).thenReturn(user)

        val result = askDeleteTransactionStep.getNextStep(chatId)

        assertAll(
            { verify(chatContextRepository).getUser(chatId) },
            { assertEquals(StepCode.REMOVE_TRANSACTION, result) }
        )
    }

    @Test
    fun `getNextStep should return to the card when user declines deletion`() {
        val user = formChatContext(flowContext = StepCode.DELETE_TRANSACTION.name, accept = false)
        whenever(chatContextRepository.getUser(chatId)).thenReturn(user)
        whenever(deleteContext.finish(chatId, confirmed = false)).thenReturn(1L)

        val result = askDeleteTransactionStep.getNextStep(chatId)

        assertAll(
            { verify(chatContextRepository).getUser(chatId) },
            { assertEquals(StepCode.TRANSACTION_CARD, result) }
        )
    }

    @Test
    fun `getNextStep should return null when user is null`() {
        whenever(chatContextRepository.getUser(chatId)).thenReturn(null)

        val result = askDeleteTransactionStep.getNextStep(chatId)

        assertAll(
            { verify(chatContextRepository).getUser(chatId) },
            { assertNull(result) }
        )
    }
}
