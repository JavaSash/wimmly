package ru.telegram.bot.adapter.service

import org.springframework.context.ApplicationEventPublisher
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.dto.enums.BotCommand
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.event.TgStepMessageEvent

/** Сопоставляет текст кнопки с действием в меню, доступном на текущем шаге диалога. */
internal class MenuInputHandler(private val eventPublisher: ApplicationEventPublisher) {

    /**
     * Кнопка [BotMenu.REPORTS_BUTTON] в главном меню открывает подменю [StepCode.REPORTS].
     * Когда подменю уже открыто, период или кнопка «Назад» выбираются из [BotMenu.reports].
     *
     * @param runCommand Запускает команду, соответствующую выбранной кнопке.
     * @return `true`, если текущий шаг принимает ввод для меню, в том числе когда текст
     * не совпал ни с одной кнопкой. На остальных шагах возвращает `false`.
     */
    fun handle(stepCode: StepCode?, message: Message, runCommand: (BotCommand, Message) -> Unit): Boolean {
        val text = message.text
        val command = when (stepCode) {
            StepCode.REPORTS -> BotMenu.reports[text]
            null, StepCode.FINAL, StepCode.MAIN_MENU,
            StepCode.HELP, StepCode.INFO, StepCode.COMMANDS -> {
                if (text == BotMenu.REPORTS_BUTTON) {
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
