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
    INFO("info", "Общая информация", showInMenu = false),
    COMMANDS("commands", "Список команд", showInMenu = false),

    //Report
    BALANCE("balance", "Текущий баланс", showInMenu = false),
    REPORT_TODAY("report_today", "Баланс на сегодня", showInMenu = false),
    REPORT_WEEK("report_week", "Баланс за неделю", showInMenu = false),
    REPORT_MONTH("report_month", "Баланс за месяц", showInMenu = false),
    REPORT_YEAR("report_year", "Баланс за год", showInMenu = false),

    // Transaction
    ADD_INCOME("add_income", "Добавить доход", showInMenu = false),
    ADD_EXPENSE("add_expense", "Добавить расход", showInMenu = false),
    SEARCH_TRANSACTIONS("search_transactions", "Поиск транзакций", showInMenu = false),
    EDIT_TRANSACTION("edit_transaction", "Редактирование транзакции", showInMenu = false),
    DELETE_TRANSACTION("delete_transaction", "Удаление транзакции", showInMenu = false),

    // not used
    ACCESS("access", "Проверить доступ", showInMenu = false),
    CONTACT("contact", "Отправить контакт", showInMenu = false),
    PHOTO("photo", "Проверить отправку фото", showInMenu = false),
    PHOTO_BUTTON("photo_button", "Проверить отправку фото с кнопками", showInMenu = false)
}
