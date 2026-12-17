package ru.telegram.bot.adapter.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.telegram.bot.adapter.dto.ExpectedScreen
import ru.telegram.bot.adapter.dto.SearchSelection
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository

@Service
class DeleteTransactionContextService(
    private val contextRepository: ChatContextRepository,
    private val searchRepository: SearchContextRepository
) {
    @Transactional
    fun initialize(chatId: Long, displayId: Long, page: Int? = null, pending: String? = null): Boolean {
        val flow = StepCode.DELETE_TRANSACTION.name
        val prepared = contextRepository.updateFlowContext(
            chatId = chatId, flow = flow,
            expectedFlow = if (pending == null) StepCode.TRANSACTION_CARD.name else null,
            expectedScreen = pending?.let { ExpectedScreen(StepCode.TRANSACTION_CARD, it) }
        )
        if (!prepared) return false
        contextRepository.updateAccept(chatId, null)
        // todo убрать везде использование check(), require()
        check(searchRepository.updateTrxId(chatId = chatId, trxId = displayId, page = page))
        return true
    }

    @Transactional
    fun finish(chatId: Long, confirmed: Boolean): Long? {
        val context = contextRepository.getUser(chatId) ?: return null
        val token = context.text ?: return null
        if (context.accept != confirmed || context.flowContext != StepCode.DELETE_TRANSACTION.name) return null
        val selection = checkNotNull(searchRepository.findById(chatId))
        val displayId = checkNotNull(selection.trxId)
        val flow = if (confirmed) {
            selection.page?.let { SearchSelection(it).encode() }
        } else {
            SearchSelection(selection.page ?: 0, displayId).encode()
        }
        // todo шаг должен определяться в степере
        val step = if (confirmed) StepCode.REMOVE_TRANSACTION else StepCode.ASK_DELETE_TRANSACTION
        val updated = contextRepository.updateFlowContext(
            chatId = chatId, flow = flow, expectedFlow = StepCode.DELETE_TRANSACTION.name,
            expectedScreen = ExpectedScreen(step, token)
        )
        if (!updated) return null
        contextRepository.updateAccept(chatId, null)
        searchRepository.clearTrxId(chatId)
        return displayId
    }
}
