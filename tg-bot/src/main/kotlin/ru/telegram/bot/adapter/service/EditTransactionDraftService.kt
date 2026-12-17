package ru.telegram.bot.adapter.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.telegram.bot.adapter.dto.ExpectedScreen
import ru.telegram.bot.adapter.dto.EditTransactionField
import ru.telegram.bot.adapter.dto.EditTransactionState
import ru.telegram.bot.adapter.dto.SearchSelection
import ru.telegram.bot.adapter.dto.budget.TransactionRs
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.repository.TransactionDraftRepository
import ru.telegram.bot.adapter.strategy.dto.BotErrors
import ru.telegram.bot.adapter.utils.Constants.Transaction.COMMENT_MAX_LENGTH
import ru.telegram.bot.adapter.utils.parseAmount
import ru.telegram.bot.adapter.utils.parseDate
import ru.telegram.bot.adapter.utils.validateStringLength

/** Связанные изменения черновика и контекста выполняются атомарно, без сетевых вызовов. */
@Service
class EditTransactionDraftService(
    private val contextRepository: ChatContextRepository,
    private val searchRepository: SearchContextRepository,
    private val draftRepository: TransactionDraftRepository
) {
    // TODO оптимизировать логику, не использовать check()
    @Transactional
    fun initialize(chatId: Long, transaction: TransactionRs, page: Int? = null, pending: String? = null): Boolean {
        val flow = EditTransactionState(transaction.id).encode()
        if (pending == null) {
            contextRepository.updateFlowContext(chatId, flow)
        } else {
            val screen = ExpectedScreen(StepCode.TRANSACTION_CARD, pending)
            if (!contextRepository.updateFlowContext(chatId = chatId, flow = flow, expectedScreen = screen)) return false
        }
        draftRepository.initializeForEdit(chatId, transaction)
        check(searchRepository.updateTrxId(chatId = chatId, trxId = transaction.displayId, page = page))
        return true
    }
// TODO дублирование очистки данных в конце команды?
    @Transactional
    fun finish(chatId: Long, pending: String): Boolean {
        val page = searchRepository.findById(chatId)?.page
        val flow = page?.let { SearchSelection(it).encode() }.orEmpty()
        val screen = ExpectedScreen(StepCode.EDIT_TRANSACTION, pending)
        if (!contextRepository.updateFlowContext(chatId = chatId, flow = flow, expectedScreen = screen)) return false
        draftRepository.clearDialogState(chatId)
        searchRepository.clearTrxId(chatId)
        return true
    }
// todo дублирование валидации с этапа создания транзакции. Вынести в 1 место и переиспользовать
    @Transactional
    fun change(chatId: Long, state: EditTransactionState, input: String?, token: String): Boolean {
        val field = state.field ?: return false
        val flow = state.copy(field = null).encode()
        val screen = ExpectedScreen(StepCode.EDIT_TRANSACTION, token)
        if (!contextRepository.updateFlowContext(chatId = chatId, flow = flow, expectedScreen = screen)) return false
        when (field) {
            EditTransactionField.CATEGORY -> draftRepository.updateCategory(chatId, input ?: throw ValidationException(field.prompt))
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
        return true
    }
}
