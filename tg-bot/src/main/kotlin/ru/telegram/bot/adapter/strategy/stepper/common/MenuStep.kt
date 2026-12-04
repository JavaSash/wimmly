package ru.telegram.bot.adapter.strategy.stepper.common

import mu.KLogging
import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.methods.send.SendMessage
import org.telegram.telegrambots.meta.generics.TelegramClient
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.service.BotMenu
import ru.telegram.bot.adapter.service.MenuStateService
import ru.telegram.bot.adapter.strategy.message.common.MainMenuMessage

@Component
class MenuStep(
    private val menuStateService: MenuStateService,
    private val mainMenuMessage: MainMenuMessage,
    private val telegramClient: TelegramClient
) : Step {
    companion object : KLogging()

    override fun getNextStep(chatId: Long): StepCode? {
        val result = runCatching { menuStateService.resetToMainMenu(chatId) }
        val message = SendMessage.builder().chatId(chatId)
        result.fold(
            onSuccess = { message.text(mainMenuMessage.message()).replyMarkup(BotMenu.keyboard(BotMenu.main.keys)) },
            onFailure = { error ->
                logger.error(error) { "Не удалось очистить диалог чата $chatId" }
                message.text("Не удалось открыть главное меню. Попробуйте ещё раз: /menu")
            }
        )
        telegramClient.execute(message.build())
        return null
    }
}
