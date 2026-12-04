package ru.telegram.bot.adapter.strategy.command.common

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.verify
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.strategy.command.CommandBasicTest

class MenuCommandTest : CommandBasicTest() {
    @Test
    fun `menu requests a reset for a registered user`() {
        mockUserFullyExists()
        val command = MenuCommand(
            chatContextRepository = chatContextRepository,
            applicationEventPublisher = applicationEventPublisher,
            userService = userService,
            transactionDraftRepository = transactionDraftRepository,
            searchContextRepository = searchContextRepository
        )

        command.execute(telegramClient, user, chat, emptyArray())

        val event = argumentCaptor<TgStepMessageEvent>()
        verify(applicationEventPublisher).publishEvent(event.capture())
        assertAll(
            { assertEquals(CHAT_ID, event.firstValue.chatId) },
            { assertEquals(StepCode.MENU, event.firstValue.stepCode) }
        )
    }
}
