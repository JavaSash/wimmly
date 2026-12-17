package ru.telegram.bot.adapter.service

import org.junit.jupiter.api.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.whenever
import org.mockito.Mock
import org.mockito.Mockito.verify
import org.telegram.telegrambots.meta.api.objects.chat.Chat
import org.telegram.telegrambots.meta.api.objects.message.Message
import org.telegram.telegrambots.meta.api.objects.User
import ru.telegram.bot.adapter.DbBasicTest
import ru.telegram.bot.adapter.domain.tables.tables.pojos.ChatContext
import ru.telegram.bot.adapter.dto.EditTransactionState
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
import ru.telegram.bot.adapter.strategy.data.transaction.SelectCategoryRepository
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
import ru.telegram.bot.adapter.strategy.stepper.transaction.RemoveTransactionStep
import ru.telegram.bot.adapter.strategy.stepper.transaction.TransactionRemovedStep
import ru.telegram.bot.adapter.strategy.stepper.transaction.SearchResultsStep
import ru.telegram.bot.adapter.strategy.stepper.transaction.TransactionCardStep
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.utils.Constants.Button.NO
import ru.telegram.bot.adapter.utils.Constants.Button.YES
import ru.telegram.bot.adapter.utils.SearchPageCallbackCodec
import java.util.UUID

class ApplicationListenerTest : DbBasicTest() {

    @Mock
    private lateinit var transactions: TransactionService

    @Mock
    private lateinit var categories: SelectCategoryRepository

    private lateinit var listener: ApplicationListener
    private lateinit var searchHandler: ApplicationListener.CallbackMessage
    private var version = UUID.randomUUID()
    private var page = 0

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
        val cards = ShowTransactionsRepository(transactions, categories)
        whenever(transactions.getUserTransactionByDisplayId(CHAT_ID, record.displayId)).thenReturn(record)
        whenever(transactions.updateTransaction(eq(record.id), any())).thenReturn(record)
        whenever(categories.getCategoryNames(record.type)).thenReturn(mapOf(record.category to "Food"))
        val drafts = EditTransactionDraftService(chatCtxRepo, searchCtxRepo, trxDraftRepo)
        val errors = ErrorService(chatCtxRepo)
        val deletion = DeleteTransactionContextService(chatCtxRepo, searchCtxRepo)
        val logic = LogicContext(mapOf(
            StepCode.MANAGE_TRANSACTIONS to ManageTransactionsChooser(chatCtxRepo, searchCtxRepo),
            StepCode.SEARCH_RESULTS to SearchResultsChooser(chatCtxRepo),
            StepCode.TRANSACTION_CARD to TransactionCardChooser(chatCtxRepo, deletion, transactions, drafts, errors),
            StepCode.EDIT_TRANSACTION to EditTransactionChooser(
                contextRepository = chatCtxRepo, draftRepository = trxDraftRepo, categoryRepository = categories,
                draftService = drafts, transactionService = transactions, errorService = errors
            ),
            StepCode.ASK_DELETE_TRANSACTION to AskDeleteTransactionChooser(chatCtxRepo)
        ), emptyMap())
        val steps = StepContext(listOf(
            ManageTransactionsStep(chatCtxRepo), SearchResultsStep(chatCtxRepo), TransactionCardStep(chatCtxRepo, errors),
            EditTransactionStep(chatCtxRepo, errors), AskDeleteTransactionStep(chatCtxRepo, deletion),
            RemoveTransactionStep(deletion, transactions, errors), TransactionRemovedStep(chatCtxRepo)
        ))
        val application = ApplicationListener(logic, steps, chatCtxRepo, messageService)
        searchHandler = application.callbackMessageBean()
        doAnswer {
            val next = steps.next(CHAT_ID, StepCode.REMOVE_TRANSACTION)
            assertEquals(StepCode.TRANSACTION_REMOVED, next)
            application.stepMessageBean().onApplicationEvent(TgStepMessageEvent(CHAT_ID, StepCode.TRANSACTION_REMOVED))
        }.whenever(messageService).sendMessageToBot(CHAT_ID, StepCode.REMOVE_TRANSACTION)
        val provider = TransactionCardRepository(chatCtxRepo, cards)
        val results = SearchResultsRepository(chatCtxRepo, transactions, searchCtxRepo, cards)
        whenever(transactions.getTransactionPage(any(), any())).thenReturn(TransactionSearchPage(listOf(record), true))
        searchCtxRepo.createSearchContext(CHAT_ID)
        searchCtxRepo.updateCategory(CHAT_ID, record.category)
        trxDraftRepo.createTransactionDraft(CHAT_ID)
        chatCtxRepo.updateUserStep(CHAT_ID, StepCode.MANAGE_TRANSACTIONS)
        chatCtxRepo.updateText(CHAT_ID, "17")
        whenever(messageService.deliverInlineScreen(any(), any())).thenAnswer {
            val current = context()
            val target = it.getArgument<StepCode>(1)
            assertEquals(target.name, current.stepCode)
            version = UUID.randomUUID()
            when (target) {
                StepCode.SEARCH_RESULTS -> {
                    page = results.getData(CHAT_ID).page
                    "17:$version:$page"
                }
                StepCode.TRANSACTION_CARD -> {
                    assertEquals(record, provider.getData(CHAT_ID).transaction)
                    "17:$version:$page"
                }
                StepCode.EDIT_TRANSACTION -> {
                    assertEquals(record.category, trxDraftRepo.getTransactionDraft(CHAT_ID)?.category)
                    assertEquals(record.id, EditTransactionState.decode(current.flowContext)?.transactionId)
                    "18"
                }
                else -> "19"
            }
        }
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
        Assertions.assertNull(trxDraftRepo.getTransactionDraft(CHAT_ID)?.amount)
        verify(transactions, never()).updateTransaction(any(), any())
        assertEquals(1, page)
        click(action(SearchPageAction.OPEN, record.displayId), StepCode.TRANSACTION_CARD)
        click(action(SearchPageAction.EDIT, record.displayId), StepCode.EDIT_TRANSACTION)
        whenever(transactions.getTransactionPage(any(), any())).thenReturn(TransactionSearchPage(emptyList(), false))
        click("edit:save", StepCode.SEARCH_RESULTS, 18)
        click("edit:save", StepCode.SEARCH_RESULTS, 18)
        assertEquals(0, page)
        Assertions.assertTrue(results.getData(CHAT_ID).transactions.isEmpty())
        Assertions.assertNull(trxDraftRepo.getTransactionDraft(CHAT_ID)?.amount)
        whenever(transactions.getTransactionPage(any(), any())).thenReturn(TransactionSearchPage(listOf(record), true))
        click(action(SearchPageAction.NEXT), StepCode.SEARCH_RESULTS)
        verify(transactions, times(1)).updateTransaction(eq(record.id), any())
        assertEquals(1, page)
        click(action(SearchPageAction.OPEN, record.displayId), StepCode.TRANSACTION_CARD)
        click(action(SearchPageAction.DELETE, record.displayId), StepCode.ASK_DELETE_TRANSACTION)
        assertEquals(StepCode.SEARCH_RESULTS.name, context().prevStep)
        click(NO, StepCode.TRANSACTION_CARD, 19)
        click(action(SearchPageAction.DELETE, record.displayId), StepCode.ASK_DELETE_TRANSACTION)
        whenever(transactions.getTransactionPage(any(), any())).thenReturn(TransactionSearchPage(emptyList(), false))
        click(YES, StepCode.TRANSACTION_REMOVED, 19)
        click(YES, StepCode.TRANSACTION_REMOVED, 19)
        assertEquals(StepCode.SEARCH_RESULTS, steps.next(CHAT_ID, StepCode.TRANSACTION_REMOVED))
        page = results.getData(CHAT_ID).page
        Assertions.assertNull(searchCtxRepo.findById(CHAT_ID)?.trxId)
        Assertions.assertNull(context().accept)
        verify(transactions, times(1)).removeTransaction(CHAT_ID, record.displayId)
        assertEquals(0, page)
        assertEquals(null, context().prevStep)
        assertEquals(record.category, searchCtxRepo.findById(CHAT_ID)?.category)
    }

    @Test
    fun `created card uses the same editor and clears the draft on return to the menu`() {
        val record = formTransactionRs()
        val drafts = EditTransactionDraftService(chatCtxRepo, searchCtxRepo, trxDraftRepo)
        val deletion = DeleteTransactionContextService(chatCtxRepo, searchCtxRepo)
        val errors = ErrorService(chatCtxRepo)
        val card = TransactionCardChooser(chatCtxRepo, deletion, transactions, drafts, errors)
        val edit = EditTransactionChooser(
            contextRepository = chatCtxRepo, draftRepository = trxDraftRepo, categoryRepository = categories,
            draftService = drafts, transactionService = transactions, errorService = errors
        )
        trxDraftRepo.createTransactionDraft(CHAT_ID)
        searchCtxRepo.createSearchContext(CHAT_ID)
        chatCtxRepo.updateUserStep(CHAT_ID, StepCode.MAIN_MENU)
        whenever(transactions.getUserTransactionByDisplayId(CHAT_ID, record.displayId)).thenReturn(record)
        whenever(transactions.updateTransaction(eq(record.id), any())).thenReturn(record)

        assertEquals(ExecuteStatus.FINAL, card.execute(CHAT_ID, callback("card:EDIT:" + record.displayId, 17)))
        assertEquals(StepCode.EDIT_TRANSACTION, TransactionCardStep(chatCtxRepo, errors).getNextStep(CHAT_ID))
        assertEquals(StepCode.MAIN_MENU.name, context().prevStep)
        chatCtxRepo.updateUserStep(CHAT_ID, StepCode.EDIT_TRANSACTION)
        chatCtxRepo.updateText(CHAT_ID, "pending")

        assertEquals(ExecuteStatus.BACK, edit.executeGuarded(CHAT_ID, callback("edit:save", 18), "pending"))
        assertEquals(StepCode.MENU, EditTransactionStep(chatCtxRepo, errors).getPrevStep(CHAT_ID))
        verify(transactions).updateTransaction(eq(record.id), any())
        Assertions.assertNull(trxDraftRepo.getTransactionDraft(CHAT_ID)?.amount)
    }

    @Test
    fun `created card deletes the selected transaction and returns to menu`() {
        val record = formTransactionRs()
        val drafts = EditTransactionDraftService(chatCtxRepo, searchCtxRepo, trxDraftRepo)
        val deletion = DeleteTransactionContextService(chatCtxRepo, searchCtxRepo)
        val errors = ErrorService(chatCtxRepo)
        val card = TransactionCardChooser(chatCtxRepo, deletion, transactions, drafts, errors)
        searchCtxRepo.createSearchContext(CHAT_ID)
        chatCtxRepo.updateUserStep(CHAT_ID, StepCode.MAIN_MENU)
        whenever(transactions.getUserTransactionByDisplayId(CHAT_ID, record.displayId)).thenReturn(record)

        assertEquals(ExecuteStatus.FINAL, card.execute(CHAT_ID, callback("card:DELETE:" + record.displayId, 17)))
        assertEquals(StepCode.ASK_DELETE_TRANSACTION, TransactionCardStep(chatCtxRepo, errors).getNextStep(CHAT_ID))
        chatCtxRepo.updateUserStep(CHAT_ID, StepCode.ASK_DELETE_TRANSACTION)
        chatCtxRepo.updateText(CHAT_ID, "pending")
        val confirmation = AskDeleteTransactionChooser(chatCtxRepo)
        assertEquals(ExecuteStatus.FINAL, confirmation.executeGuarded(CHAT_ID, callback(YES, 19), "pending"))
        assertEquals(StepCode.REMOVE_TRANSACTION, AskDeleteTransactionStep(chatCtxRepo, deletion).getNextStep(CHAT_ID))
        chatCtxRepo.updateUserStep(CHAT_ID, StepCode.REMOVE_TRANSACTION)

        assertEquals(StepCode.TRANSACTION_REMOVED, RemoveTransactionStep(deletion, transactions, errors).getNextStep(CHAT_ID))
        assertEquals(StepCode.MENU, TransactionRemovedStep(chatCtxRepo).getNextStep(CHAT_ID))
        verify(transactions).removeTransaction(CHAT_ID, record.displayId)
        Assertions.assertNull(searchCtxRepo.findById(CHAT_ID)?.trxId)
        Assertions.assertNull(context().accept)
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

    private fun context(): ChatContext {
        val user = chatCtxRepo.getUser(CHAT_ID)
        Assertions.assertNotNull(user)
        return user!!
    }

    private fun click(data: String, target: StepCode, messageId: Int = 17) {
        val callback = callback(data, messageId)
        searchHandler.onApplicationEvent(TgReceivedCallbackEvent(CHAT_ID, StepCode.valueOf(context().stepCode.orEmpty()), callback))
        assertEquals(target.name, context().stepCode)
    }

    private fun action(action: SearchPageAction, id: Long? = null) =
        SearchPageCallbackCodec.encode(SearchPageCallback(version, page, action, id))

    private fun callback(data: String, messageId: Int) = formCallbackQuery(data).apply {
        id = "test"
        from = User(CHAT_ID, "Tester", false)
        message = Message.builder().chat(Chat(CHAT_ID, "private")).messageId(messageId)
            .replyMarkup(listOf(MarkupDataDto(text = "Action", callbackData = data)).getInlineKeyboardMarkup()).build()
    }
}
