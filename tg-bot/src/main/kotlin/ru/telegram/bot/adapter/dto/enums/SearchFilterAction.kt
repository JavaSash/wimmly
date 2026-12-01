package ru.telegram.bot.adapter.dto.enums

enum class SearchFilterAction(val title: String, val row: Int, val nextStep: StepCode) {
    PERIOD("Период", 0, StepCode.ENTER_SEARCH_PERIOD),
    CATEGORY("Категория", 0, StepCode.ASK_TRANSACTION_TYPE),
    FIND("Найти", 0, StepCode.SHOW_TRANSACTIONS),
    RESET_PERIOD("Сбросить период", 1, StepCode.SEARCH_TRANSACTIONS),
    RESET_CATEGORY("Сбросить категорию", 1, StepCode.SEARCH_TRANSACTIONS);

    val callbackData: String
        get() = "$CALLBACK_PREFIX$name"

    companion object {
        const val CALLBACK_PREFIX = "search:"
    }
}
