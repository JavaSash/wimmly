package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID

class SearchTransactionsStepTest {
    @Test
    fun `search menu should wait for a filter or find action`() {
        assertNull(SearchTransactionsStep().getNextStep(CHAT_ID))
    }
}