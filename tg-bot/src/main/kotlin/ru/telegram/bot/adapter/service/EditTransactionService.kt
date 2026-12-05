package ru.telegram.bot.adapter.service

import feign.FeignException
import java.util.UUID
import mu.KLogging
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import ru.telegram.bot.adapter.domain.tables.tables.pojos.TransactionDraft
import ru.telegram.bot.adapter.dto.budget.TransactionRs
import ru.telegram.bot.adapter.dto.EditTransactionField
import ru.telegram.bot.adapter.dto.EditTransactionState
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.repository.TransactionDraftRepository
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage.Companion.cancel
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage.Companion.CATEGORY_PREFIX
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage.Companion.clearComment
import ru.telegram.bot.adapter.strategy.message.transaction.EditTransactionMessage.Companion.saveButton
import ru.telegram.bot.adapter.utils.Constants.Transaction.MAX_TRX_ID

@Service
class EditTransactionService(
    private val contextRepository: ChatContextRepository,
    private val searchRepository: SearchContextRepository,
    private val draftRepository: TransactionDraftRepository,
    private val transactionService: TransactionService,
    private val editDraftService: EditTransactionDraftService,
    private val editMessage: EditTransactionMessage,
    private val messageService: MessageService,
    private val eventPublisher: ApplicationEventPublisher,
    private val menuStateService: MenuStateService
) {

    companion object : KLogging()

    fun handleText(chatId: Long, input: String) {
        val context = contextRepository.getUser(chatId) ?: return
        val state = EditTransactionState.decode(context.flowContext.orEmpty())
        val id = state.transactionId
        if (id == null) {
            selectTransaction(chatId, input.trim())
            return
        }
        val draft = draftRepository.getTransactionDraft(chatId)
        if (!isComplete(chatId, draft)) {
            restart(chatId)
            return
        }
        val field = state.field
        if (field == null) {
            showDraft(id, requireNotNull(draft))
            return
        }
        if (field == EditTransactionField.CATEGORY) {
            send(chatId = chatId, text = field.prompt, buttons = editMessage.fieldButtons(field, requireNotNull(draft?.type)))
            return
        }
        applyField(draft = requireNotNull(draft), id = id, field = field, input = input)
    }

    fun handleCallback(chatId: Long, action: String) {
        if (action == cancel.callbackData) {
            openMenu(chatId)
            return
        }
        val flow = contextRepository.getUser(chatId)?.flowContext.orEmpty()
        val state = EditTransactionState.decode(flow)
        val id = state.transactionId
        val draft = draftRepository.getTransactionDraft(chatId)
        if (id == null || !isComplete(chatId, draft)) {
            restart(chatId)
            return
        }
        val field = state.field
        requireNotNull(draft)
        when {
            field == EditTransactionField.CATEGORY && action.startsWith(CATEGORY_PREFIX) ->
                applyField(draft = draft, id = id, field = field, input = action.removePrefix(CATEGORY_PREFIX))
            field == EditTransactionField.COMMENT && action == clearComment.callbackData ->
                applyField(draft = draft, id = id, field = field, input = null)
            field == null && action == saveButton.callbackData -> save(id, draft)
            field == null -> {
                val selected = EditTransactionField.entries.firstOrNull { it.callbackData == action }
                    ?: run {
                        showDraft(id, draft)
                        return
                    }
                contextRepository.updateFlowContext(chatId, EditTransactionState(id, selected).encode())
                send(chatId = chatId, text = selected.prompt, buttons = editMessage.fieldButtons(selected, draft.type!!))
            }
            else -> send(chatId = chatId, text = requireNotNull(field).prompt, buttons = editMessage.fieldButtons(field, draft.type!!))
        }
    }

    private fun selectTransaction(chatId: Long, input: String) {
        val number = input.toLongOrNull()
        if (number == null || number !in 1L..MAX_TRX_ID.toLong()) {
            send(chatId, "Введите номер транзакции из результатов поиска")
            return
        }
        val transaction = runCatching { transactionService.getUserTransactionByDisplayId(chatId, number) }
            .getOrElse {
                logger.warn(it) { "Не удалось найти транзакцию для редактирования в чате $chatId" }
                send(chatId, "Не удалось выполнить поиск. Повторите ввод номера или отмените действие")
                return
            }
        if (transaction == null) {
            send(chatId, "Нет транзакции с таким номером. Введите другой номер или отмените действие")
            return
        }
        editDraftService.initialize(chatId, transaction)
        send(chatId = chatId, text = editMessage.render(transaction), buttons = editMessage.actions, html = true)
    }

    private fun applyField(draft: TransactionDraft, id: UUID, field: EditTransactionField, input: String?) {
        val chatId = requireNotNull(draft.chatId)
        try {
            editDraftService.change(draft = draft, id = id, field = field, input = input)
        } catch (error: ValidationException) {
            send(chatId = chatId, text = error.message ?: field.prompt, buttons = editMessage.fieldButtons(field, draft.type!!))
            return
        }
        showDraft(id, requireNotNull(draftRepository.getTransactionDraft(chatId)))
    }

    private fun showDraft(id: UUID, draft: TransactionDraft, notice: String? = null) {
        val chatId = requireNotNull(draft.chatId)
        val transaction = TransactionRs(
            id = id,
            displayId = requireNotNull(searchRepository.findById(chatId)?.trxId),
            type = requireNotNull(draft.type),
            userId = chatId.toString(),
            category = requireNotNull(draft.category),
            amount = requireNotNull(draft.amount),
            comment = draft.comment,
            createdAt = requireNotNull(draft.date)
        )
        val text = listOfNotNull(notice, editMessage.render(transaction)).joinToString("\n\n")
        send(chatId = chatId, text = text, buttons = editMessage.actions, html = true)
    }

    private fun save(id: UUID, draft: TransactionDraft) {
        val chatId = requireNotNull(draft.chatId)
        val updated = runCatching { transactionService.updateTransaction(id, draft) }.getOrElse { error ->
            if (error is FeignException && error.status() == 404) {
                editDraftService.reset(chatId)
                send(chatId, "Транзакция больше недоступна. Введите другой номер или отмените действие.")
            } else {
                logger.warn(error) { "Сохранение транзакции не подтверждено для чата $chatId" }
                showDraft(id = id, draft = draft, notice = "Сохранение не подтверждено. Попробуйте сохранить ещё раз или отмените действие.")
            }
            return
        }
        menuStateService.resetToMainMenu(chatId)
        messageService.sendResponse(chatId, editMessage.saved(chatId, updated))
    }

    private fun isComplete(chatId: Long, draft: TransactionDraft?): Boolean =
        draft != null && draft.chatId == chatId && draft.type != null && draft.category != null &&
            draft.amount != null && draft.date != null && searchRepository.findById(chatId)?.trxId != null

    private fun restart(chatId: Long) {
        editDraftService.reset(chatId)
        send(chatId, "Введите номер транзакции из результатов поиска или отмените действие.")
    }

    private fun openMenu(chatId: Long) {
        eventPublisher.publishEvent(TgStepMessageEvent(chatId, StepCode.MENU))
    }

    private fun send(chatId: Long, text: String, buttons: List<MarkupDataDto> = listOf(cancel), html: Boolean = false) {
        contextRepository.updateText(chatId, null)
        messageService.sendResponse(chatId, editMessage.screen(chatId = chatId, text = text, buttons = buttons, html = html))
    }
}