package ru.telegram.bot.adapter.dto

import java.util.UUID

enum class EditTransactionField(val button: String, val prompt: String) {
    CATEGORY("Изменить категорию", "Выберите категорию"),
    AMOUNT("Изменить сумму", "Введите новую сумму или выражение"),
    DATE("Изменить дату", "Введите дату в формате ДД.ММ.ГГГГ или Д.М.ГГГГ"),
    COMMENT("Изменить комментарий", "Введите новый комментарий или нажмите «Очистить комментарий».");

    val callbackData: String get() = "edit:field:$name"
}
// todo вынести в общий компонент для всех классов с decode\encode
data class EditTransactionState(val transactionId: UUID, val field: EditTransactionField? = null) {
    companion object {
        fun decode(flow: String?): EditTransactionState? {
            if (flow == null) return null
            val id = runCatching { UUID.fromString(flow.substringBefore(':')) }.getOrNull() ?: return null
            if (':' !in flow) return EditTransactionState(id)
            val field = EditTransactionField.entries.firstOrNull { it.name == flow.substringAfter(':') } ?: return null
            return EditTransactionState(id, field)
        }
    }

    fun encode(): String = field?.let { "$transactionId:${it.name}" } ?: transactionId.toString()
}
