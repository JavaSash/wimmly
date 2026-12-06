package ru.telegram.bot.adapter.strategy.logic.transaction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.*
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import org.telegram.telegrambots.meta.api.objects.User
import org.telegram.telegrambots.meta.api.objects.chat.Chat
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.formTransactionRs
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.service.EditTransactionDraftService
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.service.TransactionService
import ru.telegram.bot.adapter.service.getInlineKeyboardMarkup

@ExtendWith(MockitoExtension::class)
class TransactionCardChooserTest {
    @Mock lateinit var contextRepository: ChatContextRepository
    @Mock lateinit var searchRepository: SearchContextRepository
    @Mock lateinit var transactionService: TransactionService
    @Mock lateinit var editDraftService: EditTransactionDraftService
    @Mock lateinit var errorService: ErrorService
    @InjectMocks lateinit var chooser: TransactionCardChooser

    @Test
    fun `edit selects current data for the card record without asking for a number`() {
        val transaction = formTransactionRs()
        whenever(contextRepository.claimIdleDialog(CHAT_ID)).thenReturn(true)
        whenever(transactionService.getUserTransactionByDisplayId(CHAT_ID, transaction.displayId)).thenReturn(transaction)

        val result = chooser.execute(CHAT_ID, callback("card:EDIT:${transaction.displayId}"))

        assertAll(
            { assertEquals(ExecuteStatus.FINAL, result) },
            { verify(editDraftService).initialize(CHAT_ID, transaction) },
            { verifyNoInteractions(searchRepository, errorService) }
        )
    }

    @Test
    fun `delete selects card record but never deletes it before confirmation`() {
        val transaction = formTransactionRs()
        whenever(contextRepository.claimIdleDialog(CHAT_ID)).thenReturn(true)
        whenever(transactionService.getUserTransactionByDisplayId(CHAT_ID, transaction.displayId)).thenReturn(transaction)

        assertEquals(ExecuteStatus.FINAL, chooser.execute(CHAT_ID, callback("card:DELETE:${transaction.displayId}")))
        assertAll(
            { verify(searchRepository).updateTrxId(CHAT_ID, transaction.displayId) },
            { verify(contextRepository).updateFlowContext(CHAT_ID, StepCode.DELETE_TRANSACTION.name) },
            { verify(contextRepository).updateAccept(CHAT_ID, false) },
            { verify(transactionService, never()).removeTransaction(any(), any()) },
            { verifyNoInteractions(editDraftService, errorService) }
        )
    }

    @Test
    fun `busy dialog rejects old card without replacing its context`() {
        assertEquals(ExecuteStatus.NOTHING, chooser.execute(CHAT_ID, callback("card:EDIT:1")))
        assertAll(
            { verifyNoInteractions(transactionService, editDraftService, searchRepository, errorService) },
            { verify(contextRepository, never()).updateFlowContext(any(), any()) }
        )
    }

    @Test
    fun `repeated click cannot initialize the same operation twice`() {
        val transaction = formTransactionRs()
        whenever(contextRepository.claimIdleDialog(CHAT_ID)).thenReturn(true, false)
        whenever(transactionService.getUserTransactionByDisplayId(CHAT_ID, transaction.displayId)).thenReturn(transaction)
        val callback = callback("card:EDIT:${transaction.displayId}")

        assertAll(
            { assertEquals(ExecuteStatus.FINAL, chooser.execute(CHAT_ID, callback)) },
            { assertEquals(ExecuteStatus.NOTHING, chooser.execute(CHAT_ID, callback)) },
            { verify(editDraftService).initialize(CHAT_ID, transaction) },
            { verify(transactionService).getUserTransactionByDisplayId(CHAT_ID, transaction.displayId) }
        )
    }

    @Test
    fun `two saved cards select their own records independently`() {
        val first = formTransactionRs().copy(displayId = 41L)
        val second = formTransactionRs().copy(displayId = 42L)
        whenever(contextRepository.claimIdleDialog(CHAT_ID)).thenReturn(true)
        whenever(transactionService.getUserTransactionByDisplayId(CHAT_ID, first.displayId)).thenReturn(first)
        whenever(transactionService.getUserTransactionByDisplayId(CHAT_ID, second.displayId)).thenReturn(second)

        chooser.execute(CHAT_ID, callback("card:EDIT:${first.displayId}"))
        chooser.execute(CHAT_ID, callback("card:EDIT:${second.displayId}"))

        assertAll(
            { verify(editDraftService).initialize(CHAT_ID, first) },
            { verify(editDraftService).initialize(CHAT_ID, second) }
        )
    }

    @ParameterizedTest
    @ValueSource(strings = ["card:EDIT:0", "card:DELETE:-1", "card:EDIT:abc", "card:UNKNOWN:1", "card:EDIT:1:extra", "card:EDIT:9223372036854775808"])
    fun `malformed callback cannot start an operation`(data: String) {
        assertEquals(ExecuteStatus.NOTHING, chooser.execute(CHAT_ID, callback(data)))
        verifyNoInteractions(contextRepository, transactionService, editDraftService, searchRepository, errorService)
    }

    @Test
    fun `tampered record number cannot select another transaction`() {
        val callback = callback("card:EDIT:1").apply { data = "card:EDIT:2" }
        assertEquals(ExecuteStatus.NOTHING, chooser.execute(CHAT_ID, callback))
        verifyNoInteractions(contextRepository, transactionService, editDraftService, searchRepository, errorService)
    }

    @Test
    fun `callback from another chat cannot select its matching number`() {
        val callback = callback("card:EDIT:1").apply { message = (message as Message).apply { chat = Chat(CHAT_ID + 1, "private") } }
        assertEquals(ExecuteStatus.NOTHING, chooser.execute(CHAT_ID, callback))
        verifyNoInteractions(contextRepository, transactionService, editDraftService, searchRepository, errorService)
    }

    @Test
    fun `deleted record cannot be edited or recreated`() {
        whenever(contextRepository.claimIdleDialog(CHAT_ID)).thenReturn(true)

        assertEquals(ExecuteStatus.FINAL, chooser.execute(CHAT_ID, callback("card:EDIT:1")))
        assertAll(
            { verify(errorService).logError(eq(CHAT_ID), any<ValidationException>(), eq("1"), eq(StepCode.MENU)) },
            { verifyNoInteractions(editDraftService, searchRepository) },
            { verify(transactionService, never()).addTransaction(any()) }
        )
    }

    @Test
    fun `record returned for another owner cannot initialize an edit draft`() {
        whenever(contextRepository.claimIdleDialog(CHAT_ID)).thenReturn(true)
        whenever(transactionService.getUserTransactionByDisplayId(CHAT_ID, 1L))
            .thenReturn(formTransactionRs().copy(userId = (CHAT_ID + 1).toString()))

        chooser.execute(CHAT_ID, callback("card:EDIT:1"))

        assertAll(
            { verify(errorService).logError(eq(CHAT_ID), any<ValidationException>(), eq("1"), eq(StepCode.MENU)) },
            { verifyNoInteractions(editDraftService, searchRepository) }
        )
    }

    @Test
    fun `loading failure cannot initialize an edit or delete a transaction`() {
        whenever(contextRepository.claimIdleDialog(CHAT_ID)).thenReturn(true)
        whenever(transactionService.getUserTransactionByDisplayId(CHAT_ID, 1L)).thenThrow(IllegalStateException("budget unavailable"))

        chooser.execute(CHAT_ID, callback("card:DELETE:1"))

        assertAll(
            { verify(errorService).logError(eq(CHAT_ID), any<ValidationException>(), eq("1"), eq(StepCode.MENU)) },
            { verifyNoInteractions(editDraftService, searchRepository) },
            { verify(transactionService, never()).removeTransaction(any(), any()) }
        )
    }

    private fun callback(data: String): CallbackQuery = CallbackQuery().apply {
        this.data = data
        from = User(CHAT_ID, "Tester", false)
        message = Message.builder().messageId(17).chat(Chat(CHAT_ID, "private"))
            .replyMarkup(listOf(MarkupDataDto(text = "Action", callbackData = data)).getInlineKeyboardMarkup()).build()
    }
}
