package ru.telegram.bot.adapter.strategy.message.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.EditTransactionField
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.strategy.dto.EditTransactionDto
import ru.telegram.bot.adapter.strategy.message.common.AbstractSendMessage

@Component
class EditTransactionMessage(messageWriter: MessageWriter) : AbstractSendMessage<EditTransactionDto>(messageWriter) {
    companion object {
        val saveButton = MarkupDataDto(rowPos = 2, text = "Сохранить", callbackData = "edit:save")
        val clearComment = MarkupDataDto(text = "Очистить комментарий", callbackData = "edit:clear-comment")
        const val CATEGORY_PREFIX = "edit:category:"
        val cancel = MarkupDataDto(text = "Отменить", callbackData = "edit:cancel")
    }

    private val actions = EditTransactionField.entries.mapIndexed { index, field ->
        MarkupDataDto(rowPos = index / 2, text = field.button, callbackData = field.callbackData)
    } + listOf(saveButton, cancel.copy(rowPos = 2))

    override fun inlineButtons(chatId: Long, data: EditTransactionDto?): List<MarkupDataDto> = when {
        data == null -> listOf(cancel)
        data.field == null -> actions
        else -> fieldButtons(data.field, data.categories)
    }

    private fun fieldButtons(field: EditTransactionField, categories: Map<String, String>): List<MarkupDataDto> {
        val buttons = when (field) {
            EditTransactionField.CATEGORY -> categories.entries.mapIndexed { index, (code, title) ->
                MarkupDataDto(rowPos = index / 3, text = title, callbackData = CATEGORY_PREFIX + code)
            }
            EditTransactionField.COMMENT -> listOf(clearComment)
            else -> emptyList()
        }
        return buttons + cancel.copy(rowPos = (buttons.lastOrNull()?.rowPos ?: -1) + 1)
    }
}
