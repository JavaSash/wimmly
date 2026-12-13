package ru.telegram.bot.adapter.strategy.command.transaction

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import ru.telegram.bot.adapter.dto.enums.BotCommand
import ru.telegram.bot.adapter.service.BotMenu

class DeleteTransactionCommandTest {
    @Test
    fun `deletion starts only from a transaction card`() {
        assertFalse(BotCommand.entries.any { it.command == "delete_transaction" })
        assertFalse(BotMenu.main.containsKey("Удалить транзакцию"))
    }
}
