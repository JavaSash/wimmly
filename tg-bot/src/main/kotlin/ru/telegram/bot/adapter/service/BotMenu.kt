package ru.telegram.bot.adapter.service

import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardButton
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow
import ru.telegram.bot.adapter.dto.ReplyMarkupDto
import ru.telegram.bot.adapter.dto.enums.BotCommand

internal object BotMenu {
    const val REPORTS_BUTTON = "Отчёты"
    const val BACK = "Назад"

    val main = mapOf(
        "Добавить доход" to BotCommand.ADD_INCOME,
        "Добавить расход" to BotCommand.ADD_EXPENSE,
        "Найти транзакции" to BotCommand.SEARCH_TRANSACTIONS,
        "Изменить транзакцию" to BotCommand.EDIT_TRANSACTION,
        "Удалить транзакцию" to BotCommand.DELETE_TRANSACTION,
        "Баланс" to BotCommand.BALANCE,
        REPORTS_BUTTON to null,
        "Справка" to BotCommand.HELP,
        "О боте" to BotCommand.INFO
    )

    val reports = mapOf(
        "За сегодня" to BotCommand.REPORT_TODAY,
        "За неделю" to BotCommand.REPORT_WEEK,
        "За месяц" to BotCommand.REPORT_MONTH,
        "За год" to BotCommand.REPORT_YEAR,
        BACK to BotCommand.MENU
    )

    val mainButtons = main.keys.mapIndexed { index, text ->
        ReplyMarkupDto(requestContact = false, text = text, rowPos = index / 2)
    }

    fun keyboard(labels: Collection<String>): ReplyKeyboardMarkup =
        ReplyKeyboardMarkup.builder()
            .keyboard(labels.chunked(2).map { row ->
                KeyboardRow(row.map { text -> KeyboardButton.builder().text(text).build() })
            })
            .resizeKeyboard(true)
            .oneTimeKeyboard(true)
            .build()
}
