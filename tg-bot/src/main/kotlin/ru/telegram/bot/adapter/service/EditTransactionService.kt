package ru.telegram.bot.adapter.service

import feign.FeignException
import java.util.UUID
import mu.KLogging
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import ru.telegram.bot.adapter.domain.tables.tables.pojos.TransactionDraft
import ru.telegram.bot.adapter.dto.EditTransactionField
import ru.telegram.bot.adapter.dto.EditTransactionState
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.event.TgStepMessageEvent
import ru.telegram.bot.adapter.event.TgReturnToSearchResultsEvent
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

    internal fun startFromSearch(chatId: Long, displayId: Long, page: Int, pending: String): Boolean {
        val transaction = transactionService.getUserTransactionByDisplayId(chatId, displayId)
            ?.takeIf { it.userId == chatId.toString() && it.displayId == displayId } ?: return false
        val response = editMessage.screen(chatId, editMessage.render(transaction), editMessage.actions, html = true)
        val messageId = messageService.deliverResponse(response)
        editDraftService.initializeFromSearch(chatId, transaction, page, pending, messageId)
        return true
    }

    fun handleText(chatId: Long, input: String) {
        val context = contextRepository.getUser(chatId) ?: return
        val state = EditTransactionState.decode(context.flowContext.orEmpty())
        val id = state.transactionId
        if (id == null) {
            if (state.searchPage != null) return
            selectTransaction(chatId, input.trim())
            return
        }
        val draft = draftRepository.getTransactionDraft(chatId)
        if (!isComplete(chatId, draft)) {
            restart(chatId, state.searchPage)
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

    fun handleCallback(chatId: Long, action: String, sourceMessageId: Int? = null) {
        val flow = contextRepository.getUser(chatId)?.flowContext.orEmpty()
        val state = EditTransactionState.decode(flow)
        if (state.searchPage != null && state.transactionId == null) {
            returnToSearch(chatId, state.searchPage, sourceMessageId)
            return
        }
        if (action == cancel.callbackData && state.field == null) {
            if (state.searchPage != null) returnToSearch(chatId, state.searchPage, sourceMessageId) else openMenu(chatId)
            return
        }
        val id = state.transactionId
        val draft = draftRepository.getTransactionDraft(chatId)
        if (id == null || !isComplete(chatId, draft)) {
            restart(chatId, state.searchPage)
            return
        }
        val field = state.field
        requireNotNull(draft)
        when {
            action == cancel.callbackData -> {
                contextRepository.updateFlowContext(chatId, state.copy(field = null).encode())
                showDraft(id, draft)
            }
            field == EditTransactionField.CATEGORY && action.startsWith(CATEGORY_PREFIX) ->
                applyField(draft = draft, id = id, field = field, input = action.removePrefix(CATEGORY_PREFIX))
            field == EditTransactionField.COMMENT && action == clearComment.callbackData ->
                applyField(draft = draft, id = id, field = field, input = null)
            field == null && action == saveButton.callbackData -> save(id, draft, state.searchPage, sourceMessageId)
            field == null -> {
                val selected = EditTransactionField.entries.firstOrNull { it.callbackData == action }
                    ?: run {
                        showDraft(id, draft)
                        return
                    }
                contextRepository.updateFlowContext(chatId, state.copy(field = selected).encode())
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
        val transaction = editDraftService.toTransaction(id, draft)
        val text = listOfNotNull(notice, editMessage.render(transaction)).joinToString("\n\n")
        send(chatId = chatId, text = text, buttons = editMessage.actions, html = true)
    }

    private fun save(id: UUID, draft: TransactionDraft, searchPage: Int?, sourceMessageId: Int?) {
        val chatId = requireNotNull(draft.chatId)
        val updated = runCatching { transactionService.updateTransaction(id, draft) }.getOrElse { error ->
            if (searchPage == null && error is FeignException && error.status() == 404) {
                editDraftService.reset(chatId)
                send(chatId, "Транзакция больше недоступна. Введите другой номер или отмените действие.")
            } else {
                logger.warn(error) { "Сохранение транзакции не подтверждено для чата $chatId" }
                showDraft(id = id, draft = draft, notice = "Сохранение не подтверждено. Попробуйте сохранить ещё раз или отмените действие.")
            }
            return
        }
        if (searchPage != null) {
            returnToSearch(chatId, searchPage, sourceMessageId)
            return
        }
        menuStateService.resetToMainMenu(chatId)
        messageService.sendResponse(chatId, editMessage.saved(chatId, updated))
    }

    private fun isComplete(chatId: Long, draft: TransactionDraft?): Boolean =
        draft != null && draft.chatId == chatId && draft.type != null && draft.category != null &&
            draft.amount != null && draft.date != null && searchRepository.findById(chatId)?.trxId != null

    private fun restart(chatId: Long, searchPage: Int?) {
        if (searchPage != null) {
            send(chatId, "Черновик недоступен. Нажмите «Отменить», чтобы вернуться к результатам.")
            return
        }
        editDraftService.reset(chatId)
        send(chatId, "Введите номер транзакции из результатов поиска или отмените действие.")
    }

    private fun returnToSearch(chatId: Long, page: Int, sourceMessageId: Int?) {
        contextRepository.updateFlowContext(chatId, EditTransactionState(searchPage = page).encode())
        try {
            eventPublisher.publishEvent(TgReturnToSearchResultsEvent(chatId, page))
        } catch (error: Exception) {
            logger.warn(error) { "Не удалось показать результаты поиска в чате $chatId" }
            try {
                send(
                    chatId,
                    "Не удалось показать результаты поиска. Попробуйте ещё раз",
                    listOf(cancel.copy(text = "К результатам"))
                )
            } catch (deliveryError: Exception) {
                if (sourceMessageId != null) {
                    contextRepository.replaceCallbackToken(chatId, StepCode.EDIT_TRANSACTION, null, sourceMessageId.toString())
                }
                logger.warn(deliveryError) { "Не удалось отправить кнопку возврата к поиску в чате $chatId" }
            }
        }
    }

    private fun openMenu(chatId: Long) {
        eventPublisher.publishEvent(TgStepMessageEvent(chatId, StepCode.MENU))
    }

    private fun send(chatId: Long, text: String, buttons: List<MarkupDataDto> = listOf(cancel), html: Boolean = false) {
        contextRepository.updateText(chatId, null)
        messageService.sendResponse(chatId, editMessage.screen(chatId = chatId, text = text, buttons = buttons, html = html))
    }
}
