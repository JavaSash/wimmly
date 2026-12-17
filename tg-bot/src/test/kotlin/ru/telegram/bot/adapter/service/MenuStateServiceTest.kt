package ru.telegram.bot.adapter.service

import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.mock.mockito.SpyBean
import org.springframework.context.annotation.Import
import org.springframework.context.ApplicationEventPublisher
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import org.telegram.telegrambots.meta.api.objects.chat.Chat
import org.telegram.telegrambots.meta.api.objects.message.Message
import org.telegram.telegrambots.meta.api.objects.Update
import org.telegram.telegrambots.meta.api.objects.User
import ru.telegram.bot.adapter.DbBasicTest
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.enums.TransactionBuilderAction
import ru.telegram.bot.adapter.event.TgReceivedCallbackEvent
import ru.telegram.bot.adapter.formCallbackQuery
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.strategy.LogicContext
import ru.telegram.bot.adapter.strategy.StepContext
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.TestConstants.Tx.AMOUNT_100
import ru.telegram.bot.adapter.TestConstants.Tx.TRX_ID
import ru.telegram.bot.adapter.utils.Constants.Button.YES

@Import(MenuStateService::class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MenuStateServiceTest : DbBasicTest() {
    @Autowired
    private lateinit var menuState: MenuStateService
    @SpyBean
    private lateinit var failingSearchContext: SearchContextRepository

    @BeforeEach
    fun prepareDialogue() {
        chatCtxRepo.createUser(CHAT_ID)
        trxDraftRepo.createTransactionDraft(CHAT_ID)
        searchCtxRepo.createSearchContext(CHAT_ID)
        trxDraftRepo.updateAmount(CHAT_ID, AMOUNT_100)
        searchCtxRepo.updateTrxId(CHAT_ID, TRX_ID)
        searchCtxRepo.updateCategory(CHAT_ID, "category")
        chatCtxRepo.updateFlowContext(CHAT_ID, StepCode.DELETE_TRANSACTION.name)
        chatCtxRepo.updateAccept(CHAT_ID, true)
        chatCtxRepo.updateErrorMsgAndErrorStep(CHAT_ID, "Ошибка ввода", StepCode.ENTER_AMOUNT)
    }

    @ParameterizedTest
    @EnumSource(value = StepCode::class, names = ["TRANSACTION_BUILDER", "ASK_DELETE_TRANSACTION", "EDIT_TRANSACTION"])
    fun `menu clears pending dialogue and rejects its old button after reopening the same step`(step: StepCode) {
        chatCtxRepo.updateUserStep(CHAT_ID, step)
        chatCtxRepo.updateText(CHAT_ID, "41")

        menuState.resetToMainMenu(CHAT_ID)

        val context = checkNotNull(chatCtxRepo.getUser(CHAT_ID))
        assertAll(
            { assertEquals(StepCode.MAIN_MENU.name, context.stepCode) },
            { assertNull(context.prevStep) },
            { assertNull(context.text) },
            { assertNull(context.accept) },
            { assertNull(context.flowContext) },
            { assertNull(context.errorStep) },
            { assertNull(context.errorMsg) },
            { assertNull(trxDraftRepo.getTransactionDraft(CHAT_ID)?.amount) },
            { assertNull(searchCtxRepo.findById(CHAT_ID)?.trxId) },
            { assertNull(searchCtxRepo.findById(CHAT_ID)?.category) }
        )

        chatCtxRepo.updateUserStep(CHAT_ID, step)
        chatCtxRepo.updateText(CHAT_ID, "42")

        val logic = mock<LogicContext>()
        val messages = mock<MessageService>()
        val listener = ApplicationListener(logic, mock<StepContext>(), chatCtxRepo, messages)
        val receiver = ReceiverService(ApplicationEventPublisher {
            listener.callbackMessageBean().onApplicationEvent(it as TgReceivedCallbackEvent)
        }, chatCtxRepo)
        whenever(logic.executeGuarded(eq(CHAT_ID), any<CallbackQuery>(), eq(step), any()))
            .thenReturn(ExecuteStatus.HANDLED)
        receiver.execute(callbackUpdate(step, 41))
        assertEquals("42", chatCtxRepo.getUser(CHAT_ID)?.text)
        receiver.execute(callbackUpdate(step, 42))
        receiver.execute(callbackUpdate(step, 42))

        if (step == StepCode.TRANSACTION_BUILDER) {
            verify(messages).sendMessageToBot(CHAT_ID, StepCode.CREATE_TRANSACTION)
        } else {
            verify(logic).executeGuarded(eq(CHAT_ID), any<CallbackQuery>(), eq(step), any())
        }
    }

    @Test
    fun `menu reset rolls back earlier writes when search cleanup fails`() {
        chatCtxRepo.updateUserStep(CHAT_ID, StepCode.MENU)
        chatCtxRepo.updateText(CHAT_ID, "41")
        val originalChat = chatCtxRepo.getUser(CHAT_ID)
        val originalDraft = trxDraftRepo.getTransactionDraft(CHAT_ID)
        val originalSearch = searchCtxRepo.findById(CHAT_ID)
        doThrow(IllegalStateException("search cleanup unavailable")).`when`(failingSearchContext).clearDialogState(CHAT_ID)

        assertThrows<IllegalStateException> { menuState.resetToMainMenu(CHAT_ID) }

        assertAll(
            { assertEquals(originalChat, chatCtxRepo.getUser(CHAT_ID)) },
            { assertEquals(originalDraft, trxDraftRepo.getTransactionDraft(CHAT_ID)) },
            { assertEquals(originalSearch, searchCtxRepo.findById(CHAT_ID)) }
        )
    }

    private fun callbackUpdate(step: StepCode, messageId: Int): Update {
        val data = if (step == StepCode.TRANSACTION_BUILDER) TransactionBuilderAction.DONE.callbackData(messageId.toString()) else YES
        val chat = Chat.builder().id(CHAT_ID).type("private").build()
        val sourceMessage = Message.builder().chat(chat).messageId(messageId).build()
        return Update().apply {
            callbackQuery = formCallbackQuery(data).apply {
                id = "test"
                from = User(CHAT_ID, "Test", false)
                message = sourceMessage
            }
        }
    }
}
