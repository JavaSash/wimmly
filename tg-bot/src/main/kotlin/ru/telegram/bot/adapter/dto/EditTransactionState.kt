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
data class EditTransactionState(
    val transactionId: UUID? = null,
    val field: EditTransactionField? = null,
    val searchPage: Int? = null
) {
    companion object {
        fun decode(flow: String): EditTransactionState {
            val isSearch = '@' in flow
            val searchPage = if (isSearch) {
                flow.substringAfter('@').toIntOrNull(36)?.takeIf { it >= 0 } ?: return EditTransactionState()
            } else null
            val edit = flow.substringBefore('@')
            if (edit.isEmpty()) return EditTransactionState(searchPage = searchPage)
            val id = runCatching { UUID.fromString(edit.substringBefore(':')) }.getOrNull()
                ?: return EditTransactionState()
            if (':' !in edit) return EditTransactionState(id, searchPage = searchPage)
            val fieldCode = edit.substringAfter(':')
            val field = EditTransactionField.entries.firstOrNull {
                fieldCode == if (isSearch) it.name.take(2) else it.name
            } ?: return EditTransactionState()
            return EditTransactionState(id, field, searchPage)
        }
    }

    fun encode(): String {
        // Search field codes keep the UUID, field and page within flow_context's 50 characters.
        val edit = transactionId?.let { id ->
            field?.let { "$id:${if (searchPage == null) it.name else it.name.take(2)}" } ?: id.toString()
        }.orEmpty()
        return searchPage?.let { "$edit@${it.toString(36)}" } ?: edit
    }
}