package ru.telegram.bot.adapter.dto

import java.util.UUID

enum class EditTransactionField(val button: String, val prompt: String) {
    CATEGORY("Изменить категорию", "Выберите категорию"),
    AMOUNT("Изменить сумму", "Введите новую сумму или выражение"),
    DATE("Изменить дату", "Введите дату в формате ДД.ММ.ГГГГ или Д.М.ГГГГ"),
    COMMENT("Изменить комментарий", "Введите новый комментарий или нажмите «Очистить комментарий».");

    val callbackData: String get() = "edit:field:$name"
}

/** Отсутствие UUID означает выбор записи, отсутствие поля при UUID — просмотр черновика. */
data class EditTransactionState(val transactionId: UUID? = null, val field: EditTransactionField? = null) {
    companion object {
        fun decode(flow: String): EditTransactionState {
            val id = runCatching { UUID.fromString(flow.substringBefore(':')) }.getOrNull()
                ?: return EditTransactionState()
            if (':' !in flow) return EditTransactionState(id)
            val field = EditTransactionField.entries.firstOrNull { it.name == flow.substringAfter(':') }
                ?: return EditTransactionState()
            return EditTransactionState(id, field)
        }
    }

    fun encode(): String = transactionId?.let { id ->
        field?.let { "$id:${it.name}" } ?: id.toString()
    }.orEmpty()
}