package ru.telegram.bot.adapter.service

import mu.KLogging
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.telegram.telegrambots.meta.api.methods.send.SendMessage
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto
import org.telegram.telegrambots.meta.api.objects.InputFile
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardRemove
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardButton
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow
import org.telegram.telegrambots.meta.generics.TelegramClient
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.dto.ReplyMarkupDto
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.enums.StepType
import ru.telegram.bot.adapter.event.TgInlineMessageSentEvent
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.strategy.MessageContext
import ru.telegram.bot.adapter.strategy.StepContext
import ru.telegram.bot.adapter.strategy.dto.DataModel

/**
 * Формирует и отправляет сообщения Telegram для текущего шага диалога.
 */
@Service
class MessageService(
    private val telegramClient: TelegramClient, // отправщик сообщения. В статье через TelegramSender
    private val messageContext: MessageContext<DataModel>, // Формирование текстовок сообщения
    private val applicationEventPublisher: ApplicationEventPublisher,
    private val stepContext: StepContext // Выбор следующего этапа
) {

    companion object : KLogging()

    /**
     * Выбирает способ отправки по [StepCode.type]. Для [StepType.NO_MESSAGE] отправка пропускается.
     * Если шаг не ждёт ответа пользователя и [StepContext] определяет следующий шаг,
     * публикует [TgStepMessageEvent] для продолжения диалога.
     */
    fun sendMessageToBot(
        chatId: Long,
        stepCode: StepCode
    ) {
        when (stepCode.type) {
            StepType.SEND_MESSAGE,
            StepType.REPLY_KEYBOARD_MARKUP -> telegramClient.execute(sendMessage(chatId, stepCode))
            StepType.INLINE_KEYBOARD_MARKUP -> sendInlineMessage(chatId, stepCode)
            StepType.SEND_PHOTO -> telegramClient.execute(sendPhoto(chatId, stepCode))
            StepType.NO_MESSAGE -> logger.info { "$$$ Step $stepCode has ${StepType.NO_MESSAGE.name} type, skipping message" }
        }
        if (!stepCode.botPause) { // если нет паузы, то формируем следующее сообщение
            val nextStep = stepContext.next(chatId, stepCode)
            if (nextStep != null) { // Отправляем событие только если есть следующий шаг
                applicationEventPublisher.publishEvent(
                    TgStepMessageEvent(
                        chatId = chatId,
                        stepCode = nextStep
                    )
                )
            }
        }
    }

    /**
     * После отправки публикует ID сообщения для проверки актуальности inline-кнопок.
     * На шаге [StepCode.TRANSACTION_BUILDER] актуальность определяется токеном превью.
     */
    private fun sendInlineMessage(chatId: Long, stepCode: StepCode) {
        sendResponse(chatId = chatId, response = sendMessage(chatId, stepCode), registerInline = stepCode != StepCode.TRANSACTION_BUILDER)
    }

    fun answerUnavailableCallback(callbackId: String) {
        telegramClient.execute(AnswerCallbackQuery.builder().callbackQueryId(callbackId)
            .text("Кнопка недоступна. Завершите текущий диалог или отмените его: /menu").build())
    }

    fun sendResponse(chatId: Long, response: SendMessage, registerInline: Boolean = true) {
        val message = telegramClient.execute(response)
        if (!registerInline || response.replyMarkup !is InlineKeyboardMarkup) return
        val messageId = message?.messageId ?: return
        applicationEventPublisher.publishEvent(TgInlineMessageSentEvent(chatId, messageId))
    }

    private fun sendPhoto(chatId: Long, stepCode: StepCode): SendPhoto {
        val photoMessage =
            messageContext.getPhotoMessage(chatId, stepCode)
                ?: throw IllegalArgumentException("photo data is empty")

        val replyMarkup = photoMessage.inlineButtons
            .takeIf { it.isNotEmpty() }?.getInlineKeyboardMarkup() ?: ReplyKeyboardRemove(true)

        return SendPhoto.builder()
            .chatId(chatId)
            .caption(photoMessage.message)
            .photo(InputFile(photoMessage.file, "file"))
            .replyMarkup(replyMarkup)
            .build()
    }

    /**
     * Собирает текстовый ответ. Приоритет имеют inline-кнопки, затем reply-кнопки
     * из модели сообщения и клавиатура меню для шага. Если кнопок нет, скрывает reply-клавиатуру.
     */
    private fun sendMessage(chatId: Long, stepCode: StepCode): SendMessage {
        val message = messageContext.getMessage(chatId, stepCode)
            ?: throw IllegalStateException("message is null")
        val markup = message.inlineButtons.getInlineKeyboardMarkup()
            .takeIf { it.keyboard.isNotEmpty() }
            ?: message.replyButtons.takeIf { it.isNotEmpty() }?.getReplyMarkup()
            ?: menuMarkup(stepCode)
            ?: ReplyKeyboardRemove(true)

        val sendMessage = SendMessage.builder()
            .chatId(chatId)
            .text(message.message)
            .replyMarkup(markup)
            .build()

        sendMessage.enableHtml(true)

        return sendMessage
    }

    /** Выбирает главное меню или подменю отчётов для шагов, на которых доступна навигация. */
    private fun menuMarkup(stepCode: StepCode): ReplyKeyboardMarkup? = when (stepCode) {
        StepCode.REPORTS -> BotMenu.keyboard(BotMenu.reports.keys)
        StepCode.MAIN_MENU, StepCode.HELP, StepCode.INFO, StepCode.COMMANDS,
        StepCode.BALANCE, StepCode.REPORT_TODAY, StepCode.REPORT_WEEK,
        StepCode.REPORT_MONTH, StepCode.REPORT_YEAR, StepCode.TRANSACTION_REMOVED ->
            BotMenu.keyboard(BotMenu.main.keys)
        else -> null
    }

    private fun List<ReplyMarkupDto>.getReplyMarkup(): ReplyKeyboard {
        val keyboardRows = withIndex().groupBy { (index, button) -> button.rowPos ?: index }.values.map { row ->
            KeyboardRow(row.map { (_, button) ->
                KeyboardButton.builder().text(button.text).requestContact(button.requestContact).build()
            })
        }
        val markup = ReplyKeyboardMarkup.builder().keyboard(keyboardRows)
        if (any { it.rowPos != null }) {
            markup.resizeKeyboard(true).oneTimeKeyboard(true)
        }
        return markup.build()
    }
}

// Формируем модель кнопок
internal fun List<MarkupDataDto>.getInlineKeyboardMarkup(): InlineKeyboardMarkup {

    var inlineKeyboardButtonsInner: MutableList<InlineKeyboardButton>
    val inlineKeyboardButtons: MutableList<MutableList<InlineKeyboardButton>> = mutableListOf()

    this.groupBy { it.rowPos }.toSortedMap().forEach { entry: Map.Entry<Int, List<MarkupDataDto>> ->
        inlineKeyboardButtonsInner = mutableListOf()
        entry.value.forEach { markup: MarkupDataDto ->
            val button = InlineKeyboardButton(markup.text)
            button.callbackData = markup.callbackData
            inlineKeyboardButtonsInner.add(button)
        }
        inlineKeyboardButtons.add(inlineKeyboardButtonsInner.toMutableList())
    }
    val rows = inlineKeyboardButtons.map { InlineKeyboardRow(it) }
    return InlineKeyboardMarkup(rows)
}
