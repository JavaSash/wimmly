package ru.telegram.bot.adapter.strategy.message.transaction

import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.methods.send.SendMessage
import ru.telegram.bot.adapter.dto.budget.TransactionRs
import ru.telegram.bot.adapter.dto.EditTransactionField
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.service.BotMenu
import ru.telegram.bot.adapter.service.getInlineKeyboardMarkup
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.strategy.data.transaction.SelectCategoryRepository
import ru.telegram.bot.adapter.strategy.dto.TransactionItem
import ru.telegram.bot.adapter.strategy.message.common.AbstractSendMessage
import ru.telegram.bot.adapter.utils.Constants.Transaction.DATE_FORMAT
import ru.telegram.bot.adapter.utils.Constants.Transaction.EXPENSE_RU
import ru.telegram.bot.adapter.utils.Constants.Transaction.INCOME
import ru.telegram.bot.adapter.utils.Constants.Transaction.INCOME_RU
import ru.telegram.bot.adapter.utils.formatDate
import ru.telegram.bot.adapter.utils.formatMoney

@Component
class EditTransactionMessage(
    messageWriter: MessageWriter,
    private val categoryRepository: SelectCategoryRepository
) : AbstractSendMessage<TransactionItem>(messageWriter) {
    companion object {
        val saveButton = MarkupDataDto(rowPos = 2, text = "Сохранить", callbackData = "edit:save")
        val clearComment = MarkupDataDto(text = "Очистить комментарий", callbackData = "edit:clear-comment")
        const val CATEGORY_PREFIX = "edit:category:"
        val cancel = MarkupDataDto(text = "Отменить", callbackData = "edit:cancel")
    }

    val actions = EditTransactionField.entries.mapIndexed { index, field ->
        MarkupDataDto(rowPos = index / 2, text = field.button, callbackData = field.callbackData)
    } + listOf(saveButton, cancel.copy(rowPos = 2))

    fun fieldButtons(field: EditTransactionField, type: String): List<MarkupDataDto> {
        val buttons = when (field) {
            EditTransactionField.CATEGORY -> categoryRepository.getCategoryNames(type).entries.mapIndexed { index, (code, title) ->
                MarkupDataDto(rowPos = index / 3, text = title, callbackData = CATEGORY_PREFIX + code)
            }
            EditTransactionField.COMMENT -> listOf(clearComment)
            else -> emptyList()
        }
        return buttons + cancel.copy(rowPos = (buttons.lastOrNull()?.rowPos ?: -1) + 1)
    }

    fun screen(chatId: Long, text: String, buttons: List<MarkupDataDto>, html: Boolean): SendMessage =
        SendMessage.builder().chatId(chatId).text(text).replyMarkup(buttons.getInlineKeyboardMarkup()).build()
            .also { it.enableHtml(html) }

    fun saved(chatId: Long, transaction: TransactionRs): SendMessage =
        SendMessage.builder().chatId(chatId).text("Транзакция обновлена.\n\n" + render(transaction))
            .parseMode("HTML").replyMarkup(BotMenu.keyboard(BotMenu.main.keys)).build()

    override fun inlineButtons(chatId: Long, data: TransactionItem?): List<MarkupDataDto> =
        if (data == null) listOf(cancel) else actions

    fun render(transaction: TransactionRs): String = message(toItem(transaction))

    fun toItem(transaction: TransactionRs): TransactionItem = TransactionItem(
            displayId = transaction.displayId,
            formattedDate = transaction.createdAt.formatDate(DATE_FORMAT),
            category = categoryRepository.getCategoryNames(transaction.type)[transaction.category] ?: transaction.category,
            type = if (transaction.type == INCOME) INCOME_RU else EXPENSE_RU,
            amount = transaction.amount.formatMoney(groupThousands = true),
            comment = transaction.comment?.takeIf { it.isNotBlank() }
    )
}
