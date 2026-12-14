package ru.telegram.bot.adapter.strategy.data.transaction

import org.springframework.stereotype.Repository
import ru.telegram.bot.adapter.dto.EditTransactionState
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.repository.TransactionDraftRepository
import ru.telegram.bot.adapter.strategy.data.common.AbstractRepository
import ru.telegram.bot.adapter.strategy.dto.EditTransactionDto
import ru.telegram.bot.adapter.strategy.dto.TransactionItem
import ru.telegram.bot.adapter.utils.Constants.Transaction.DATE_FORMAT
import ru.telegram.bot.adapter.utils.Constants.Transaction.EXPENSE_RU
import ru.telegram.bot.adapter.utils.Constants.Transaction.INCOME
import ru.telegram.bot.adapter.utils.Constants.Transaction.INCOME_RU
import ru.telegram.bot.adapter.utils.formatDate
import ru.telegram.bot.adapter.utils.formatMoney
// todo тут кажется все репозитории не нужны, данных должно хватить из 2х
@Repository
class EditTransactionRepository(
    private val contextRepository: ChatContextRepository,
    private val draftRepository: TransactionDraftRepository,
    private val searchRepository: SearchContextRepository,
    private val categoryRepository: SelectCategoryRepository
) : AbstractRepository<EditTransactionDto>() {
    override fun getData(chatId: Long): EditTransactionDto? {
        val state = EditTransactionState.decode(contextRepository.getUser(chatId)?.flowContext) ?: return null
        val draft = draftRepository.getTransactionDraft(chatId) ?: return null
        val type = draft.type ?: return null
        val category = draft.category ?: return null
        val categories = categoryRepository.getCategoryNames(type)
        val item = TransactionItem(
            displayId = searchRepository.findById(chatId)?.trxId ?: return null,
            formattedDate = draft.date?.formatDate(DATE_FORMAT) ?: return null,
            category = categories[category] ?: category,
            type = if (type == INCOME) INCOME_RU else EXPENSE_RU,
            amount = draft.amount?.formatMoney(groupThousands = true) ?: return null,
            comment = draft.comment?.takeIf { it.isNotBlank() }
        )
        return EditTransactionDto(item = item, categories = categories, field = state.field)
    }
}
