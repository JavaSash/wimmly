package ru.telegram.bot.adapter.api

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.verify
import org.telegram.telegrambots.longpolling.BotSession
import org.telegram.telegrambots.meta.api.methods.commands.SetMyCommands
import org.telegram.telegrambots.meta.generics.TelegramClient
import ru.telegram.bot.adapter.config.BotProperty
import ru.telegram.bot.adapter.service.ReceiverService

@ExtendWith(MockitoExtension::class)
class TelegramConsumerTest {
    @Mock
    private lateinit var receiverService: ReceiverService

    @Mock
    private lateinit var telegramClient: TelegramClient

    @Mock
    private lateinit var botSession: BotSession

    @Test
    fun `registration publishes Russian descriptions with existing public command identifiers`() {
        val consumer = TelegramConsumer(
            botProperty = BotProperty(username = "test_bot"),
            receiverService = receiverService,
            commands = emptyList(),
            telegramClient = telegramClient
        )
        val expectedIdentifiers = listOf(
            "start", "menu", "help", "info", "commands", "balance", "report_today", "report_week",
            "report_month", "report_year", "add_income", "add_expense", "search_transactions", "delete_transaction"
        )
        val request = argumentCaptor<SetMyCommands>()
        val russianLetter = Regex("[А-Яа-яЁё]")

        consumer.afterRegistration(botSession)

        assertAll(
            { verify(telegramClient).execute(request.capture()) },
            { assertEquals(expectedIdentifiers, request.firstValue.commands.map { it.command }) },
            { assertEquals("Открыть меню", request.firstValue.commands.single { it.command == "menu" }.description) },
            { assertTrue(request.firstValue.commands.all { russianLetter.containsMatchIn(it.description) }) }
        )
    }
}
