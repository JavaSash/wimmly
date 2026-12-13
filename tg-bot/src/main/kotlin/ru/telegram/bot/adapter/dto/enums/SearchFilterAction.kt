package ru.telegram.bot.adapter.dto.enums

enum class SearchFilterAction(val title: String, val row: Int) {
    PERIOD("Период", 0),
    CATEGORY("Категория", 0),
    FIND("Найти", 0),
    RESET_PERIOD("Сбросить период", 1),
    RESET_CATEGORY("Сбросить категорию", 1);

    val callbackData: String
        get() = "$CALLBACK_PREFIX$name"

    companion object {
        const val CALLBACK_PREFIX = "search:"
    }
}
