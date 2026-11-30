package ru.telegram.bot.adapter.strategy.data.transaction

import org.springframework.stereotype.Repository
import ru.telegram.bot.adapter.repository.TransactionDraftRepository
import ru.telegram.bot.adapter.strategy.data.common.AbstractRepository
import ru.telegram.bot.adapter.strategy.dto.TransactionBuilderDto
import ru.telegram.bot.adapter.utils.Constants.Transaction.DATE_FORMAT
import ru.telegram.bot.adapter.utils.Constants.Transaction.EXPENSE_RU
import ru.telegram.bot.adapter.utils.Constants.Transaction.INCOME
import ru.telegram.bot.adapter.utils.Constants.Transaction.INCOME_RU
import ru.telegram.bot.adapter.utils.Constants.Transaction.UNKNOWN_CATEGORY
import ru.telegram.bot.adapter.utils.formatDate
import ru.telegram.bot.adapter.utils.formatMoney

@Repository
class TransactionBuilderRepository(
    private val draftRepository: TransactionDraftRepository,
    private val categoryRepository: SelectCategoryRepository
) : AbstractRepository<TransactionBuilderDto>() {

    override fun getData(chatId: Long): TransactionBuilderDto {
        val draft = checkNotNull(draftRepository.getTransactionDraft(chatId))
        val type = checkNotNull(draft.type)
        val categoryName = categoryRepository.getCategoryNames(type)[draft.category]
        return TransactionBuilderDto(
            type = if (type == INCOME) INCOME_RU else EXPENSE_RU,
            category = categoryName ?: UNKNOWN_CATEGORY,
            amount = checkNotNull(draft.amount).formatMoney(groupThousands = true),
            formattedDate = draft.date?.formatDate(DATE_FORMAT),
            comment = draft.comment
        )
    }
}
