package ru.telegram.bot.adapter.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.telegram.telegrambots.meta.api.objects.chat.Chat
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.domain.tables.tables.pojos.ChatContext
import ru.telegram.bot.adapter.dto.EditTransactionField
import ru.telegram.bot.adapter.dto.EditTransactionState
import ru.telegram.bot.adapter.dto.ExpectedScreen
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.dto.SearchSelection
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.formCallbackQuery
import ru.telegram.bot.adapter.formChatContext
import ru.telegram.bot.adapter.formSearchContext
import ru.telegram.bot.adapter.formTransactionDraft
import ru.telegram.bot.adapter.formTransactionRs
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.repository.TransactionDraftRepository
import ru.telegram.bot.adapter.strategy.data.transaction.SelectCategoryRepository
import ru.telegram.bot.adapter.strategy.logic.transaction.EditTransactionChooser
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage
import ru.telegram.bot.adapter.strategy.stepper.transaction.EditTransactionStep

@ExtendWith(MockitoExtension::class)
class EditTransactionCancelTest {
    @Mock lateinit var contextRepository: ChatContextRepository
    @Mock lateinit var searchRepository: SearchContextRepository
    @Mock lateinit var draftRepository: TransactionDraftRepository
    @Mock lateinit var categories: SelectCategoryRepository
    @Mock lateinit var transactionService: TransactionService

    private lateinit var chooser: EditTransactionChooser
    private val screen = ExpectedScreen(StepCode.EDIT_TRANSACTION, "pending")

    @BeforeEach
    fun setup() {
        val drafts = EditTransactionDraftService(contextRepository, searchRepository, draftRepository)
        chooser = EditTransactionChooser(
            contextRepository = contextRepository, draftRepository = draftRepository, categoryRepository = categories,
            draftService = drafts, transactionService = transactionService, errorService = ErrorService(contextRepository)
        )
    }

    @ParameterizedTest
    @EnumSource(EditTransactionField::class)
    fun `cancel in a field preserves the draft and returns to the editor`(field: EditTransactionField) {
        val state = EditTransactionState(formTransactionRs().id, field)
        prepareEditor(state)
        val editor = state.copy(field = null).encode()
        whenever(contextRepository.updateFlowContext(chatId = CHAT_ID, flow = editor, expectedScreen = screen)).thenReturn(true)

        val result = chooser.executeGuarded(CHAT_ID, cancelCallback(), "pending")

        assertAll(
            { assertEquals(ExecuteStatus.FINAL, result) },
            { verify(contextRepository).updateFlowContext(chatId = CHAT_ID, flow = editor, expectedScreen = screen) },
            { verifyNoInteractions(draftRepository, searchRepository, transactionService) }
        )
    }

    @Test
    fun `full cancel clears the draft and selection and restores the search page`() {
        prepareEditor(EditTransactionState(formTransactionRs().id))
        val page = 2
        whenever(searchRepository.findById(CHAT_ID)).thenReturn(formSearchContext().apply { this.page = page })
        val search = SearchSelection(page).encode()
        whenever(contextRepository.updateFlowContext(chatId = CHAT_ID, flow = search, expectedScreen = screen)).thenReturn(true)

        val result = chooser.executeGuarded(CHAT_ID, cancelCallback(), "pending")

        assertAll(
            { assertEquals(ExecuteStatus.BACK, result) },
            { verify(draftRepository).clearDialogState(CHAT_ID) },
            { verify(searchRepository).clearTrxId(CHAT_ID) },
            { verifyNoInteractions(transactionService) }
        )
    }

    @Test
    fun `unconfirmed save is reported and preserves the draft for retry`() {
        val record = formTransactionRs()
        val user = prepareEditor(EditTransactionState(record.id))
        val draft = formTransactionDraft().apply {
            category = record.category
            amount = record.amount
            date = record.createdAt
        }
        whenever(draftRepository.getTransactionDraft(CHAT_ID)).thenReturn(draft)
        whenever(transactionService.updateTransaction(record.id, draft)).thenThrow(IllegalStateException("Backend unavailable"))

        val result = chooser.executeGuarded(CHAT_ID, callback(EditTransactionMessage.saveButton.callbackData), "pending")

        assertAll(
            { assertEquals(ExecuteStatus.FINAL, result) },
            { verify(contextRepository).updateErrorMsgAndErrorStep(eq(CHAT_ID), any(), eq(StepCode.EDIT_TRANSACTION)) },
            { verify(draftRepository, never()).clearDialogState(CHAT_ID) },
            { verifyNoInteractions(searchRepository) }
        )
        user.errorStep = StepCode.EDIT_TRANSACTION.name
        assertEquals(StepCode.ERROR, EditTransactionStep(contextRepository, ErrorService(contextRepository)).getNextStep(CHAT_ID))
    }

    @Test
    fun `invalid amount records a retry error without writing a new amount`() {
        val state = EditTransactionState(formTransactionRs().id, EditTransactionField.AMOUNT)
        prepareEditor(state)
        whenever(contextRepository.updateFlowContext(chatId = CHAT_ID, flow = state.copy(field = null).encode(), expectedScreen = screen))
            .thenReturn(true)

        chooser.execute(CHAT_ID, Message.builder().text("invalid").build())

        assertAll(
            { verify(contextRepository).updateErrorMsgAndErrorStep(eq(CHAT_ID), any(), eq(StepCode.EDIT_TRANSACTION)) },
            { verifyNoInteractions(draftRepository, transactionService) }
        )
    }

    private fun prepareEditor(state: EditTransactionState): ChatContext {
        val context = formChatContext(state.encode()).apply {
            stepCode = StepCode.EDIT_TRANSACTION.name
            text = "pending"
        }
        whenever(contextRepository.getUser(CHAT_ID)).thenReturn(context)
        return context
    }

    private fun cancelCallback() = callback(EditTransactionMessage.cancel.callbackData)

    private fun callback(data: String) = formCallbackQuery(data).apply {
        message = Message.builder().messageId(17).chat(Chat(CHAT_ID, "private"))
            .replyMarkup(listOf(MarkupDataDto(text = "Cancel", callbackData = data)).getInlineKeyboardMarkup()).build()
    }
}
