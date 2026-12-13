package ru.telegram.bot.adapter.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.telegram.bot.adapter.domain.tables.tables.pojos.TransactionDraft
import ru.telegram.bot.adapter.dto.EditTransactionField
import ru.telegram.bot.adapter.dto.EditTransactionState
import ru.telegram.bot.adapter.dto.budget.TransactionRs
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.repository.TransactionDraftRepository
import ru.telegram.bot.adapter.strategy.data.transaction.SelectCategoryRepository
import ru.telegram.bot.adapter.strategy.dto.BotErrors
import ru.telegram.bot.adapter.utils.Constants.Transaction.COMMENT_MAX_LENGTH
import ru.telegram.bot.adapter.utils.parseAmount
import ru.telegram.bot.adapter.utils.parseDate
import ru.telegram.bot.adapter.utils.validateStringLength
import java.util.UUID
// TODO есть сомнения насчёт переплетения ответственностей в текущем сервисе
/** Связанные изменения черновика и контекста выполняются атомарно, без сетевых вызовов. */
@Service
class EditTransactionDraftService(
    private val contextRepository: ChatContextRepository,
    private val searchRepository: SearchContextRepository,
    private val draftRepository: TransactionDraftRepository,
    private val categoryRepository: SelectCategoryRepository
) {
    @Transactional
    fun initialize(chatId: Long, transaction: TransactionRs) {
        saveDraft(chatId, transaction)
        contextRepository.updateFlowContext(chatId, EditTransactionState(transaction.id).encode())
    }

    @Transactional
    fun initializeFromSearch(chatId: Long, transaction: TransactionRs, page: Int, pending: String): Boolean {
        val state = EditTransactionState(transaction.id, searchPage = page)
        if (!contextRepository.updateReservedFlow(chatId, StepCode.TRANSACTION_CARD, pending, state.encode())) return false
        saveDraft(chatId, transaction)
        return true
    }

    @Transactional
    fun finishSearchEdit(chatId: Long, pending: String, page: Int): Boolean {
        val flow = EditTransactionState(searchPage = page).encode()
        if (!contextRepository.updateReservedFlow(chatId, StepCode.EDIT_TRANSACTION, pending, flow)) return false
        draftRepository.clearDialogState(chatId)
        searchRepository.clearTrxId(chatId)
        return true
    }

    @Transactional
    fun change(draft: TransactionDraft, id: UUID, field: EditTransactionField, input: String?) {
        val chatId = requireNotNull(draft.chatId)
        when (field) {
            EditTransactionField.CATEGORY -> {
                val code = input?.takeIf { it in categoryRepository.getCategoryNames(requireNotNull(draft.type)) }
                    ?: throw ValidationException(field.prompt)
                draftRepository.updateCategory(chatId, code)
            }
            EditTransactionField.AMOUNT -> draftRepository.updateAmount(chatId, parseAmount(input))
            EditTransactionField.DATE -> draftRepository.updateTransactionDate(chatId, parseDate(input.orEmpty().trim()))
            EditTransactionField.COMMENT -> {
                if (input != null) {
                    if (input.isBlank()) throw ValidationException(field.prompt)
                    input.validateStringLength(maxLength = COMMENT_MAX_LENGTH, errorMsg = BotErrors.TOO_LONG_COMMENT.msg)
                }
                draftRepository.updateComment(chatId, input)
            }
        }
        val state = EditTransactionState.decode(contextRepository.getUser(chatId)?.flowContext.orEmpty())
        contextRepository.updateFlowContext(chatId, EditTransactionState(id, searchPage = state.searchPage).encode())
    }

    @Transactional
    fun reset(chatId: Long) {
        contextRepository.updateFlowContext(chatId, StepCode.EDIT_TRANSACTION.name)
        draftRepository.clearDialogState(chatId)
        searchRepository.clearDialogState(chatId)
    }

    fun currentTransaction(chatId: Long): TransactionRs? {
        val state = EditTransactionState.decode(contextRepository.getUser(chatId)?.flowContext.orEmpty())
        val id = state.transactionId ?: return null
        val draft = draftRepository.getTransactionDraft(chatId) ?: return null
        return toTransaction(id, draft)
    }

    fun toTransaction(id: UUID, draft: TransactionDraft): TransactionRs = TransactionRs(
        id = id,
        displayId = requireNotNull(searchRepository.findById(requireNotNull(draft.chatId))?.trxId),
        type = requireNotNull(draft.type),
        userId = draft.chatId.toString(),
        category = requireNotNull(draft.category),
        amount = requireNotNull(draft.amount),
        comment = draft.comment,
        createdAt = requireNotNull(draft.date)
    )

    private fun saveDraft(chatId: Long, transaction: TransactionRs) {
        draftRepository.initializeForEdit(chatId, transaction)
        check(searchRepository.updateTrxId(chatId, transaction.displayId)) { "Не удалось сохранить номер транзакции" }
    }
}
