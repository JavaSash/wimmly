package ru.telegram.bot.adapter.service

import org.junit.jupiter.api.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.whenever
import org.mockito.Mock
import org.mockito.Mockito.verify
import org.telegram.telegrambots.meta.api.objects.chat.Chat
import org.telegram.telegrambots.meta.api.objects.message.Message
import org.telegram.telegrambots.meta.api.objects.User
import ru.telegram.bot.adapter.DbBasicTest
import ru.telegram.bot.adapter.dto.budget.TransactionSearchPage
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.SearchFilterAction
import ru.telegram.bot.adapter.dto.enums.SearchPageAction
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.event.TgReceivedCallbackEvent
import ru.telegram.bot.adapter.event.TgReceivedMessageEvent
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.formCallbackQuery
import ru.telegram.bot.adapter.formTransactionRs
import ru.telegram.bot.adapter.strategy.data.transaction.SearchResultsRepository
import ru.telegram.bot.adapter.strategy.data.transaction.ShowTransactionsRepository
import ru.telegram.bot.adapter.strategy.data.transaction.TransactionCardRepository
import ru.telegram.bot.adapter.strategy.dto.SearchPageCallback
import ru.telegram.bot.adapter.strategy.logic.transaction.AskDeleteTransactionChooser
import ru.telegram.bot.adapter.strategy.logic.transaction.EditTransactionChooser
import ru.telegram.bot.adapter.strategy.logic.transaction.ManageTransactionsChooser
import ru.telegram.bot.adapter.strategy.logic.transaction.SearchResultsChooser
import ru.telegram.bot.adapter.strategy.logic.transaction.TransactionCardChooser
import ru.telegram.bot.adapter.strategy.LogicContext
import ru.telegram.bot.adapter.strategy.StepContext
import ru.telegram.bot.adapter.strategy.stepper.transaction.AskDeleteTransactionStep
import ru.telegram.bot.adapter.strategy.stepper.transaction.EditTransactionStep
import ru.telegram.bot.adapter.strategy.stepper.transaction.ManageTransactionsStep
import ru.telegram.bot.adapter.strategy.stepper.transaction.SearchResultsStep
import ru.telegram.bot.adapter.strategy.stepper.transaction.TransactionCardStep
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.utils.Constants.Button.NO
import ru.telegram.bot.adapter.utils.Constants.Button.YES
import ru.telegram.bot.adapter.utils.SearchPageCallbackCodec
import java.util.UUID

class ApplicationListenerTest : DbBasicTest() {

    private lateinit var listener: ApplicationListener

    @Mock
    private lateinit var logicContext: LogicContext

    @Mock
    private lateinit var stepContext: StepContext

    @Mock
    private lateinit var messageService: MessageService

    @BeforeEach
    fun setup() {
        listener = ApplicationListener(
            logicContext = logicContext,
            stepContext = stepContext,
            chatContextRepository = chatCtxRepo,
            messageService = messageService
        )
        chatCtxRepo.createUser(CHAT_ID)
    }

    @Test
    fun `search preserves filters page and card origin through edit and deletion callbacks`() {
        val record = formTransactionRs()
        val transactions = mock<TransactionService>()
        val cards = mock<ShowTransactionsRepository>()
        whenever(transactions.getUserTransactionByDisplayId(CHAT_ID, record.displayId)).thenReturn(record)
        whenever(cards.findOwnedTransaction(CHAT_ID, record.displayId)).thenReturn(record)
        val drafts = EditTransactionDraftService(chatCtxRepo, searchCtxRepo, trxDraftRepo, mock())
        val editor = EditTransactionService(chatCtxRepo, searchCtxRepo, trxDraftRepo, transactions, drafts,
            mock(), messageService, mock(), mock())
        val errors = ErrorService(chatCtxRepo)
        val deletion = SearchCardDeletionService(chatCtxRepo, cards, transactions)
        val logic = LogicContext(mapOf(
            StepCode.MANAGE_TRANSACTIONS to ManageTransactionsChooser(chatCtxRepo, searchCtxRepo),
            StepCode.SEARCH_RESULTS to SearchResultsChooser(chatCtxRepo),
            StepCode.TRANSACTION_CARD to TransactionCardChooser(chatCtxRepo, searchCtxRepo, transactions, drafts, errors),
            StepCode.EDIT_TRANSACTION to EditTransactionChooser(editor),
            StepCode.ASK_DELETE_TRANSACTION to AskDeleteTransactionChooser(deletion, chatCtxRepo)
        ), emptyMap())
        val steps = StepContext(listOf(ManageTransactionsStep(chatCtxRepo), SearchResultsStep(chatCtxRepo),
            TransactionCardStep(chatCtxRepo, errors), EditTransactionStep(chatCtxRepo), AskDeleteTransactionStep(chatCtxRepo)))
        val handler = ApplicationListener(logic, steps, chatCtxRepo, messageService).callbackMessageBean()
        val provider = TransactionCardRepository(chatCtxRepo, cards)
        val results = SearchResultsRepository(chatCtxRepo, transactions, searchCtxRepo, cards)
        whenever(transactions.getTransactionPage(any(), any())).thenReturn(TransactionSearchPage(listOf(record), true))
        searchCtxRepo.createSearchContext(CHAT_ID)
        searchCtxRepo.updateCategory(CHAT_ID, record.category)
        trxDraftRepo.createTransactionDraft(CHAT_ID)
        chatCtxRepo.updateUserStep(CHAT_ID, StepCode.MANAGE_TRANSACTIONS)
        chatCtxRepo.updateText(CHAT_ID, "17")
        fun context() = checkNotNull(chatCtxRepo.getUser(CHAT_ID))
        var version = UUID.randomUUID()
        var page = 0
        fun token() = "17:$version:$page"
        whenever(messageService.deliverInlineScreen(any(), any())).thenAnswer {
            val current = context()
            val target = it.getArgument<StepCode>(1)
            assertEquals(target.name, current.stepCode)
            version = UUID.randomUUID()
            when (target) {
                StepCode.SEARCH_RESULTS -> {
                    page = results.getData(CHAT_ID).page
                    token()
                }
                StepCode.TRANSACTION_CARD -> {
                    assertEquals(record, provider.getData(CHAT_ID).transaction)
                    token()
                }
                StepCode.EDIT_TRANSACTION -> {
                    assertEquals(record.id, drafts.currentTransaction(CHAT_ID)?.id)
                    "18"
                }
                else -> "19"
            }
        }
        fun click(data: String, target: StepCode, messageId: Int = 17) {
            val callback = formCallbackQuery(data).apply {
                id = "test"
                from = User(CHAT_ID, "Tester", false)
                message = Message.builder().chat(Chat(CHAT_ID, "private")).messageId(messageId)
                    .replyMarkup(listOf(MarkupDataDto(text = "Action", callbackData = data)).getInlineKeyboardMarkup()).build()
            }
            handler.onApplicationEvent(TgReceivedCallbackEvent(CHAT_ID, StepCode.valueOf(context().stepCode!!), callback))
            assertEquals(target.name, context().stepCode)
        }
        fun action(action: SearchPageAction, id: Long? = null) =
            SearchPageCallbackCodec.encode(SearchPageCallback(version, page, action, id))

        click(SearchFilterAction.FIND.callbackData, StepCode.SEARCH_RESULTS)
        assertEquals(0, page)
        val next = action(SearchPageAction.NEXT)
        click(next, StepCode.SEARCH_RESULTS)
        click(next, StepCode.SEARCH_RESULTS)
        assertEquals(1, page)
        click(action(SearchPageAction.OPEN, record.displayId), StepCode.TRANSACTION_CARD)
        assertEquals(StepCode.SEARCH_RESULTS.name, context().prevStep)
        click(action(SearchPageAction.RETURN), StepCode.SEARCH_RESULTS)
        assertEquals(1, page)
        click(action(SearchPageAction.OPEN, record.displayId), StepCode.TRANSACTION_CARD)
        click(action(SearchPageAction.EDIT, record.displayId), StepCode.EDIT_TRANSACTION)
        assertEquals(StepCode.SEARCH_RESULTS.name, context().prevStep)
        click("edit:cancel", StepCode.SEARCH_RESULTS, 18)
        verify(transactions, never()).updateTransaction(any(), any())
        assertEquals(1, page)
        click(action(SearchPageAction.OPEN, record.displayId), StepCode.TRANSACTION_CARD)
        click(action(SearchPageAction.EDIT, record.displayId), StepCode.EDIT_TRANSACTION)
        click("edit:save", StepCode.SEARCH_RESULTS, 18)
        click("edit:save", StepCode.SEARCH_RESULTS, 18)
        verify(transactions, times(1)).updateTransaction(eq(record.id), any())
        assertEquals(1, page)
        click(action(SearchPageAction.OPEN, record.displayId), StepCode.TRANSACTION_CARD)
        click(action(SearchPageAction.DELETE, record.displayId), StepCode.ASK_DELETE_TRANSACTION)
        assertEquals(StepCode.SEARCH_RESULTS.name, context().prevStep)
        click(NO, StepCode.TRANSACTION_CARD, 19)
        click(action(SearchPageAction.DELETE, record.displayId), StepCode.ASK_DELETE_TRANSACTION)
        whenever(transactions.getTransactionPage(any(), any())).thenReturn(TransactionSearchPage(emptyList(), false))
        click(YES, StepCode.SEARCH_RESULTS, 19)
        click(YES, StepCode.SEARCH_RESULTS, 19)
        verify(transactions, times(1)).removeTransaction(CHAT_ID, record.displayId)
        assertEquals(0, page)
        assertEquals(null, context().prevStep)
        assertEquals(record.category, searchCtxRepo.findById(CHAT_ID)?.category)
    }

    @Nested
    inner class MessageTest {

        @Test
        fun `should handle text message and trigger next step`() {
            val event = TgReceivedMessageEvent(
                chatId = CHAT_ID,
                message = mock(),
                stepCode = StepCode.START
            )
            val nextStep = StepCode.BALANCE

            whenever(stepContext.next(event.chatId, event.stepCode)).thenReturn(nextStep)

            listener.messageBean().onApplicationEvent(event)

            val user = chatCtxRepo.getUser(event.chatId)
            assertAll(
                { verify(logicContext).execute(event.chatId, event.message, event.stepCode) },
                { verify(stepContext).next(event.chatId, event.stepCode) },
                { assertEquals(nextStep.name, user?.stepCode) },
                { verify(messageService).sendMessageToBot(event.chatId, nextStep) }
            )
        }

        @Test
        fun `should not send message when nextStep is null`() {
            val event = TgReceivedMessageEvent(
                chatId = CHAT_ID,
                message = mock(),
                stepCode = StepCode.START
            )

            whenever(stepContext.next(event.chatId, event.stepCode)).thenReturn(null)

            listener.messageBean().onApplicationEvent(event)

            assertAll(
                { verify(logicContext).execute(event.chatId, event.message, event.stepCode) },
                { verify(stepContext).next(event.chatId, event.stepCode) },
                { verify(messageService, never()).sendMessageToBot(any(), any()) }
            )
        }
    }

    @Nested
    inner class StepMessageTest {

        @Test
        fun `should update step in database and send message`() {
            val event = TgStepMessageEvent(
                chatId = CHAT_ID,
                stepCode = StepCode.BALANCE
            )

            listener.stepMessageBean().onApplicationEvent(event)

            val user = chatCtxRepo.getUser(event.chatId)
            assertAll(
                { assertEquals(event.stepCode.name, user?.stepCode) },
                { verify(messageService).sendMessageToBot(event.chatId, event.stepCode) }
            )
        }

        @Test
        fun `should handle multiple step updates`() {
            val event1 = TgStepMessageEvent(
                chatId = CHAT_ID,
                stepCode = StepCode.ENTER_AMOUNT
            )
            val event2 = TgStepMessageEvent(
                chatId = event1.chatId,
                stepCode = StepCode.ASK_COMMENT
            )

            listener.stepMessageBean().onApplicationEvent(event1)
            listener.stepMessageBean().onApplicationEvent(event2)

            val user = chatCtxRepo.getUser(event1.chatId)

            assertAll(
                { assertEquals(event2.stepCode.name, user?.stepCode) },
                { verify(messageService).sendMessageToBot(event1.chatId, event1.stepCode) },
                { verify(messageService).sendMessageToBot(event2.chatId, event2.stepCode) }
            )
        }
    }

    @Nested
    inner class CallbackMessageTest {
        private fun currentCallback() = formCallbackQuery("category").apply {
            chatCtxRepo.updateUserStep(CHAT_ID, StepCode.SELECT_CATEGORY)
            chatCtxRepo.updateText(CHAT_ID, "17")
            id = "callback"
            message = Message.builder()
                .chat(Chat(CHAT_ID, "private")).messageId(17).build()
        }


        @Test
        fun `should handle callback with FINAL status and trigger next step`() {
            val event = TgReceivedCallbackEvent(
                chatId = CHAT_ID,
                callback = currentCallback(),
                stepCode = StepCode.SELECT_CATEGORY
            )
            val nextStep = StepCode.ENTER_AMOUNT

            whenever(logicContext.execute(event.chatId, event.callback, event.stepCode)).thenReturn(ExecuteStatus.FINAL)
            whenever(stepContext.next(event.chatId, event.stepCode)).thenReturn(nextStep)

            listener.callbackMessageBean().onApplicationEvent(event)

            val user = chatCtxRepo.getUser(event.chatId)
            assertAll(
                { verify(logicContext).execute(event.chatId, event.callback, event.stepCode) },
                { verify(stepContext).next(event.chatId, event.stepCode) },
                { assertEquals(nextStep.name, user?.stepCode) },
                { verify(messageService).sendMessageToBot(event.chatId, nextStep) }
            )
        }

        @Test
        fun `should reject callback returning NOTHING`() {
            val event = TgReceivedCallbackEvent(
                chatId = CHAT_ID,
                callback = currentCallback(),
                stepCode = StepCode.SELECT_CATEGORY
            )

            whenever(
                logicContext.execute(
                    event.chatId,
                    event.callback,
                    event.stepCode
                )
            ).thenReturn(ExecuteStatus.NOTHING)

            listener.callbackMessageBean().onApplicationEvent(event)
            verify(messageService).answerUnavailableCallback(event.callback.id)
        }

        @Test
        fun `should not send message when nextStep is null after FINAL`() {
            val event = TgReceivedCallbackEvent(
                chatId = CHAT_ID,
                callback = currentCallback(),
                stepCode = StepCode.SELECT_CATEGORY
            )

            whenever(logicContext.execute(event.chatId, event.callback, event.stepCode)).thenReturn(ExecuteStatus.FINAL)
            whenever(stepContext.next(event.chatId, event.stepCode)).thenReturn(null)

            listener.callbackMessageBean().onApplicationEvent(event)

            assertAll(
                { verify(logicContext).execute(event.chatId, event.callback, event.stepCode) },
                { verify(stepContext).next(event.chatId, event.stepCode) },
                { verify(messageService, never()).sendMessageToBot(any(), any()) }
            )
        }
    }
}