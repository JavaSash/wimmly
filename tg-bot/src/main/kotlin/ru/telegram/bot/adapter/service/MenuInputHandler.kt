package ru.telegram.bot.adapter.service

import org.springframework.context.ApplicationEventPublisher
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.dto.enums.BotCommand
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.event.TgStepMessageEvent

internal class MenuInputHandler(private val eventPublisher: ApplicationEventPublisher) {

    fun handle(
        stepCode: StepCode?,
        message: Message,
        runCommand: (BotCommand, Message) -> Unit
    ): Boolean {
        val text = message.text
        val command = when (stepCode) {
            StepCode.REPORTS -> BotMenu.reports[text]
            null, StepCode.FINAL, StepCode.MENU, StepCode.MAIN_MENU,
            StepCode.HELP, StepCode.INFO, StepCode.COMMANDS -> {
                if (text == BotMenu.REPORTS) {
                    eventPublisher.publishEvent(TgStepMessageEvent(message.chatId, StepCode.REPORTS))
                }
                BotMenu.main[text]
            }
            else -> return false
        }
        command?.let { runCommand(it, message) }
        return true
    }
}
