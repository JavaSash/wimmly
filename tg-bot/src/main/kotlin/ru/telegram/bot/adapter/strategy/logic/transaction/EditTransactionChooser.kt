package ru.telegram.bot.adapter.strategy.logic.transaction

import mu.KLogging
import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.dto.ExpectedScreen
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.EditTransactionField
import ru.telegram.bot.adapter.dto.EditTransactionState
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.TransactionDraftRepository
import ru.telegram.bot.adapter.service.EditTransactionDraftService
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.service.TransactionService
import ru.telegram.bot.adapter.strategy.data.transaction.SelectCategoryRepository
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser
import ru.telegram.bot.adapter.strategy.logic.common.MessageChooser
import ru.telegram.bot.adapter.strategy.logic.common.hasInlineButton
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage.Companion.CATEGORY_PREFIX
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage.Companion.cancel
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage.Companion.clearComment
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage.Companion.saveButton

@Component
class EditTransactionChooser(
    private val contextRepository: ChatContextRepository,
    private val draftRepository: TransactionDraftRepository,
    private val categoryRepository: SelectCategoryRepository,
    private val draftService: EditTransactionDraftService,
    private val transactionService: TransactionService,
    private val errorService: ErrorService
) : MessageChooser, CallbackChooser {

    companion object : KLogging()

    override fun execute(chatId: Long, message: Message) {
        val context = contextRepository.getUser(chatId) ?: return
        val state = EditTransactionState.decode(context.flowContext) ?: return
        if (state.field == null || state.field == EditTransactionField.CATEGORY) return
        change(chatId = chatId, state = state, input = message.text.orEmpty(), token = context.text ?: return)
    }
// TODO выглядит как костыль
    override fun execute(chatId: Long, callbackQuery: CallbackQuery) = ExecuteStatus.NOTHING
// TODO упростить логику
    override fun executeGuarded(chatId: Long, callbackQuery: CallbackQuery, pending: String): ExecuteStatus {
        if (!callbackQuery.hasInlineButton()) return ExecuteStatus.NOTHING
        val action = callbackQuery.data ?: return ExecuteStatus.NOTHING
        val context = contextRepository.getUser(chatId) ?: return ExecuteStatus.NOTHING
        if (context.stepCode != StepCode.EDIT_TRANSACTION.name || context.text != pending) return ExecuteStatus.NOTHING
        val state = EditTransactionState.decode(context.flowContext)
        if (action == cancel.callbackData && state?.field == null) return finish(chatId, pending)
        if (state == null) return ExecuteStatus.NOTHING

        val nextField = when {
            action == cancel.callbackData -> null
            state.field == EditTransactionField.CATEGORY && action.startsWith(CATEGORY_PREFIX) -> {
                val type = draftRepository.getTransactionDraft(chatId)?.type ?: return ExecuteStatus.NOTHING
                val code = action.removePrefix(CATEGORY_PREFIX)
                if (code !in categoryRepository.getCategoryNames(type)) return retry(chatId, state.field.prompt)
                return change(chatId = chatId, state = state, input = code, token = pending)
            }
            state.field == EditTransactionField.COMMENT && action == clearComment.callbackData ->
                return change(chatId = chatId, state = state, input = null, token = pending)
            state.field != null -> return ExecuteStatus.NOTHING
            action == saveButton.callbackData -> return save(chatId = chatId, state = state, pending = pending)
            else -> EditTransactionField.entries.firstOrNull { it.callbackData == action } ?: return ExecuteStatus.NOTHING
        }
        val flow = state.copy(field = nextField).encode()
        val screen = ExpectedScreen(StepCode.EDIT_TRANSACTION, pending)
        return if (contextRepository.updateFlowContext(chatId = chatId, flow = flow, expectedScreen = screen)) {
            ExecuteStatus.FINAL
        } else ExecuteStatus.NOTHING
    }

    private fun change(chatId: Long, state: EditTransactionState, input: String?, token: String): ExecuteStatus =
        try {
            if (draftService.change(chatId = chatId, state = state, input = input, token = token)) {
                ExecuteStatus.FINAL
            } else ExecuteStatus.NOTHING
        } catch (error: ValidationException) {
            retry(chatId, error.message ?: "Проверьте введённое значение.")
        }

    private fun save(chatId: Long, state: EditTransactionState, pending: String): ExecuteStatus {
        val draft = draftRepository.getTransactionDraft(chatId)
        if (draft == null || draft.chatId != chatId || draft.type == null || draft.category == null ||
            draft.date == null || draft.amount == null) {
            return retry(chatId, "Черновик недоступен. Нажмите «Отменить».")
        }
        try {
            val updated = transactionService.updateTransaction(state.transactionId, draft)
            check(updated.id == state.transactionId && updated.userId == chatId.toString())
        } catch (error: Exception) {
            logger.warn(error) { "Сохранение транзакции не подтверждено для чата $chatId" }
            return retry(chatId, "Сохранение не подтверждено. Попробуйте сохранить ещё раз или отмените действие.")
        }
        return finish(chatId, pending)
    }

    private fun retry(chatId: Long, message: String): ExecuteStatus {
        errorService.logError(chatId = chatId, exc = ValidationException(message), data = null, errorStep = StepCode.EDIT_TRANSACTION)
        return ExecuteStatus.FINAL
    }

    private fun finish(chatId: Long, pending: String): ExecuteStatus =
        if (draftService.finish(chatId, pending)) ExecuteStatus.BACK else ExecuteStatus.NOTHING
}
