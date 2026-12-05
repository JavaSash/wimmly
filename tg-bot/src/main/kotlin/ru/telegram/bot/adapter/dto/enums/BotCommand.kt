package ru.telegram.bot.adapter.dto.enums

/**
 * START("start", "Start work")
 * START - command
 * "start" - bot command in tg
 * "Start work" - text description
 */
enum class BotCommand(val command: String, val desc: String, val showInMenu: Boolean = true) {
    // Common
    START("start", "Запустить бота"),
    MENU("menu", "Открыть меню"),
    HELP("help", "Как пользоваться"),
    INFO("info", "Общая информация"),
    COMMANDS("commands", "Список команд"),

    //Report
    BALANCE("balance", "Текущий баланс"),
    REPORT_TODAY("report_today", "Баланс на сегодня"),
    REPORT_WEEK("report_week", "Баланс за неделю"),
    REPORT_MONTH("report_month", "Баланс за месяц"),
    REPORT_YEAR("report_year", "Баланс за год"),

    // Transaction
    ADD_INCOME("add_income", "Добавить доход"),
    ADD_EXPENSE("add_expense", "Добавить расход"),
    SEARCH_TRANSACTIONS("search_transactions", "Поиск транзакций"),
    EDIT_TRANSACTION("edit_transaction", "Редактирование транзакции"),
    DELETE_TRANSACTION("delete_transaction", "Удаление транзакции"),

    // not used
    ACCESS("access", "Проверить доступ", showInMenu = false),
    CONTACT("contact", "Отправить контакт", showInMenu = false),
    PHOTO("photo", "Проверить отправку фото", showInMenu = false),
    PHOTO_BUTTON("photo_button", "Проверить отправку фото с кнопками", showInMenu = false)
}
