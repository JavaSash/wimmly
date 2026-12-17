package ru.telegram.bot.adapter.repository

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import ru.telegram.bot.adapter.DbBasicTest
import ru.telegram.bot.adapter.TestConstants.Chat.TEXT
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.strategy.dto.BotErrors

class ChatContextRepositoryTest : DbBasicTest() {

    @ParameterizedTest
    @ValueSource(longs = [999L, -123L])
    fun `isUserExist should return false when user does not exist`(id: Long) {
        assertFalse(chatCtxRepo.isUserExist(id))
    }

    @Test
    fun `isUserExist should return true when user exists`() {
        val user = chatCtxRepo.createUser(CHAT_ID)
        assertTrue(chatCtxRepo.isUserExist(user.id!!))
    }

    @Test
    fun `should create user`() {
        val user = chatCtxRepo.createUser(CHAT_ID)

        assertAll(
            { assertEquals(CHAT_ID, user.id) },
            { assertEquals(StepCode.START.toString(), user.stepCode) },
        )
    }

    @Test
    fun `card origin is nullable and only changes on the current screen transition`() {
        val user = chatCtxRepo.createUser(CHAT_ID)
        assertNull(user.prevStep)
        chatCtxRepo.updateUserStep(CHAT_ID, StepCode.SEARCH_RESULTS)
        chatCtxRepo.updateText(CHAT_ID, "current")

        assertFalse(chatCtxRepo.advanceCallbackStep(
            chatId = CHAT_ID, currentStep = StepCode.SEARCH_RESULTS, token = "stale", nextStep = StepCode.TRANSACTION_CARD
        ))
        assertNull(chatCtxRepo.getUser(CHAT_ID)?.prevStep)
        assertEquals(StepCode.SEARCH_RESULTS.name, chatCtxRepo.getUser(CHAT_ID)?.stepCode)

        assertTrue(chatCtxRepo.advanceCallbackStep(
            chatId = CHAT_ID, currentStep = StepCode.SEARCH_RESULTS, token = "current", nextStep = StepCode.TRANSACTION_CARD
        ))
        assertEquals(StepCode.SEARCH_RESULTS.name, chatCtxRepo.getUser(CHAT_ID)?.prevStep)
        assertTrue(chatCtxRepo.advanceCallbackStep(
            chatId = CHAT_ID, currentStep = StepCode.TRANSACTION_CARD, token = "current", nextStep = StepCode.SEARCH_RESULTS
        ))
        assertNull(chatCtxRepo.getUser(CHAT_ID)?.prevStep)
    }

    @Test
    fun `getUser should return user`() {
        chatCtxRepo.createUser(CHAT_ID)

        val user = chatCtxRepo.getUser(CHAT_ID)

        assertAll(
            { assertNotNull(user) },
            { assertEquals(CHAT_ID, user!!.id) },
        )
    }

    @Test
    fun `should update step`() {
        chatCtxRepo.createUser(CHAT_ID)

        val updated = chatCtxRepo.updateUserStep(CHAT_ID, StepCode.START)

        assertEquals(StepCode.START.toString(), updated.stepCode)
    }

    @Test
    fun `should clear dialog state`() {
        chatCtxRepo.createUser(CHAT_ID)
        chatCtxRepo.updateUserStep(CHAT_ID, StepCode.CREATE_TRANSACTION)
        chatCtxRepo.updateText(CHAT_ID, TEXT)
        chatCtxRepo.updateAccept(CHAT_ID, true)
        chatCtxRepo.updateFlowContext(CHAT_ID, StepCode.CREATE_TRANSACTION.name)

        chatCtxRepo.clearDialogState(CHAT_ID)

        val user = chatCtxRepo.getUser(CHAT_ID)!!
        assertAll(
            { assertNull(user.stepCode) },
            { assertNull(user.text) },
            { assertNull(user.accept) },
            { assertNull(user.flowContext) },
        )
    }

    @Test
    fun `should update text`() {
        chatCtxRepo.createUser(CHAT_ID)

        chatCtxRepo.updateText(CHAT_ID, TEXT)

        val user = chatCtxRepo.getUser(CHAT_ID)!!

        assertAll(
            { assertEquals(CHAT_ID, user.id) },
            { assertEquals(TEXT, user.text) }
        )
    }

    @Test
    fun `only the current transaction preview can be consumed once`() {
        chatCtxRepo.createUser(CHAT_ID)
        chatCtxRepo.updateUserStep(CHAT_ID, StepCode.TRANSACTION_BUILDER)
        val oldToken = "first-preview"
        val currentToken = "current-preview"
        chatCtxRepo.updateText(CHAT_ID, oldToken)
        chatCtxRepo.updateText(CHAT_ID, currentToken)

        val oldAccepted = chatCtxRepo.consumeTransactionPreview(CHAT_ID, oldToken)
        val currentAccepted = chatCtxRepo.consumeTransactionPreview(CHAT_ID, currentToken)
        val repeatAccepted = chatCtxRepo.consumeTransactionPreview(CHAT_ID, currentToken)

        chatCtxRepo.updateText(CHAT_ID, currentToken)
        chatCtxRepo.updateUserStep(CHAT_ID, StepCode.ENTER_AMOUNT)
        val outsideBuilderAccepted = chatCtxRepo.consumeTransactionPreview(CHAT_ID, currentToken)

        assertAll(
            { assertFalse(oldAccepted) },
            { assertTrue(currentAccepted) },
            { assertFalse(repeatAccepted) },
            { assertFalse(outsideBuilderAccepted) }
        )
    }

    @Test
    fun `should update error message and step`() {
        val errMsg = BotErrors.INVALID_AMOUNT.msg
        chatCtxRepo.createUser(CHAT_ID)

        chatCtxRepo.updateErrorMsgAndErrorStep(
            CHAT_ID,
            errMsg,
            StepCode.START
        )

        val user = chatCtxRepo.getUser(CHAT_ID)!!

        assertAll(
            { assertEquals(errMsg, user.errorMsg) },
            { assertEquals(StepCode.START.toString(), user.errorStep) }
        )
    }

    @Test
    fun `should update flow context`() {
        val flow = StepCode.CREATE_TRANSACTION.name
        chatCtxRepo.createUser(CHAT_ID)

        chatCtxRepo.updateFlowContext(CHAT_ID, flow)

        val user = chatCtxRepo.getUser(CHAT_ID)!!

        assertAll(
            { assertEquals(CHAT_ID, user.id) },
            { assertEquals(flow, user.flowContext) }
        )
    }

    @Test
    fun `should clear error data`() {
        chatCtxRepo.createUser(CHAT_ID)

        chatCtxRepo.updateErrorMsgAndErrorStep(
            CHAT_ID,
            BotErrors.INVALID_AMOUNT.msg,
            StepCode.START
        )

        chatCtxRepo.clearErrorData(CHAT_ID)

        val user = chatCtxRepo.getUser(CHAT_ID)!!

        assertAll(
            { assertNull(user.errorMsg) },
            { assertNull(user.errorStep) }
        )
    }
}
