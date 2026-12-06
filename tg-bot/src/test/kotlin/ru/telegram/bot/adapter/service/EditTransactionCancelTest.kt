package ru.telegram.bot.adapter.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.*
import org.springframework.context.ApplicationEventPublisher
import org.telegram.telegrambots.meta.api.methods.send.SendMessage
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.EditTransactionField
import ru.telegram.bot.adapter.dto.EditTransactionState
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.formChatContext
import ru.telegram.bot.adapter.formSearchContext
import ru.telegram.bot.adapter.formTransactionDraft
import ru.telegram.bot.adapter.formTransactionRs
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.repository.TransactionDraftRepository
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage

@ExtendWith(MockitoExtension::class)
class EditTransactionCancelTest {
    @Mock lateinit var contextRepository: ChatContextRepository
    @Mock lateinit var searchRepository: SearchContextRepository
    @Mock lateinit var draftRepository: TransactionDraftRepository
    @Mock lateinit var transactionService: TransactionService
    @Mock lateinit var editDraftService: EditTransactionDraftService
    @Mock lateinit var editMessage: EditTransactionMessage
    @Mock lateinit var messageService: MessageService
    @Mock lateinit var eventPublisher: ApplicationEventPublisher
    @Mock lateinit var menuStateService: MenuStateService
    @InjectMocks lateinit var service: EditTransactionService

    @ParameterizedTest
    @EnumSource(EditTransactionField::class)
    fun `cancel in a field returns to the unchanged draft without saving`(field: EditTransactionField) {
        val saved = formTransactionRs()
        val draft = formTransactionDraft().apply {
            type = saved.type; category = saved.category; amount = saved.amount; date = saved.createdAt; comment = "Already edited"
        }
        val current = saved.copy(comment = draft.comment)
        whenever(contextRepository.getUser(CHAT_ID)).thenReturn(formChatContext(EditTransactionState(saved.id, field).encode()))
        whenever(draftRepository.getTransactionDraft(CHAT_ID)).thenReturn(draft)
        whenever(searchRepository.findById(CHAT_ID)).thenReturn(formSearchContext())
        whenever(editDraftService.toTransaction(saved.id, draft)).thenReturn(current)
        whenever(editMessage.render(current)).thenReturn("Current draft")
        whenever(editMessage.screen(eq(CHAT_ID), eq("Current draft"), any(), eq(true)))
            .thenReturn(SendMessage.builder().chatId(CHAT_ID).text("Current draft").build())

        service.handleCallback(CHAT_ID, EditTransactionMessage.cancel.callbackData)

        assertAll(
            { verify(contextRepository).updateFlowContext(CHAT_ID, EditTransactionState(saved.id).encode()) },
            { verify(editMessage).render(current) },
            { verify(messageService).sendResponse(eq(CHAT_ID), any(), eq(true)) },
            { verifyNoInteractions(transactionService, menuStateService, eventPublisher) },
            { verify(editDraftService, never()).reset(any()) },
            { verify(draftRepository, never()).clearDialogState(any()) }
        )
    }

    @Test
    fun `cancel alongside save closes the entire edit without saving`() {
        val saved = formTransactionRs()
        whenever(contextRepository.getUser(CHAT_ID)).thenReturn(formChatContext(EditTransactionState(saved.id).encode()))

        service.handleCallback(CHAT_ID, EditTransactionMessage.cancel.callbackData)

        val event = argumentCaptor<TgStepMessageEvent>()
        assertAll(
            { verify(eventPublisher).publishEvent(event.capture()) },
            { assertEquals(StepCode.MENU, event.firstValue.stepCode) },
            { verifyNoInteractions(transactionService, draftRepository, searchRepository, messageService) }
        )
    }
}
