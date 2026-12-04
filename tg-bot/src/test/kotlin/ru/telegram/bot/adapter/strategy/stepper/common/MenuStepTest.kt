package ru.telegram.bot.adapter.strategy.stepper.common

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.telegram.telegrambots.meta.api.methods.send.SendMessage
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup
import org.telegram.telegrambots.meta.generics.TelegramClient
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.service.MenuStateService
import ru.telegram.bot.adapter.strategy.message.common.MainMenuMessage

@ExtendWith(MockitoExtension::class)
class MenuStepTest {
    @Mock
    private lateinit var menuState: MenuStateService
    @Mock
    private lateinit var mainMenuMessage: MainMenuMessage
    @Mock
    private lateinit var telegramClient: TelegramClient
    @InjectMocks
    private lateinit var menuStep: MenuStep

    @Test
    fun `menu is sent after reset succeeds`() {
        whenever(mainMenuMessage.message(null)).thenReturn("Выберите действие.")

        val nextStep = menuStep.getNextStep(CHAT_ID)

        val request = argumentCaptor<SendMessage>()
        inOrder(menuState, telegramClient) {
            verify(menuState).resetToMainMenu(CHAT_ID)
            verify(telegramClient).execute(request.capture())
        }
        val keyboard = assertInstanceOf(ReplyKeyboardMarkup::class.java, request.firstValue.replyMarkup)
        assertAll(
            { assertNull(nextStep) },
            { assertEquals("Выберите действие.", request.firstValue.text) },
            { assertEquals(listOf("Добавить доход", "Добавить расход", "Найти транзакции", "Удалить транзакцию", "Баланс", "Отчёты", "Справка", "О боте"), keyboard.keyboard.flatten().map { it.text }) }
        )
    }

    @Test
    fun `failed reset prompts a retry without displaying the main menu`() {
        doThrow(IllegalStateException("reset unavailable")).`when`(menuState).resetToMainMenu(CHAT_ID)

        val nextStep = menuStep.getNextStep(CHAT_ID)

        val request = argumentCaptor<SendMessage>()
        verify(telegramClient).execute(request.capture())
        assertAll(
            { assertNull(nextStep) },
            { assertNull(request.firstValue.replyMarkup) },
            { assertTrue(request.firstValue.text.contains("/menu")) },
            { verifyNoInteractions(mainMenuMessage) }
        )
    }
}
