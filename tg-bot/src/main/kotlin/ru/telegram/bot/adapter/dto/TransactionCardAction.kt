package ru.telegram.bot.adapter.dto

enum class TransactionCardAction(val button: String) {
    EDIT("Редактировать"),
    DELETE("Удалить");

    companion object {
        const val CALLBACK_PREFIX = "card:"
    }
}
