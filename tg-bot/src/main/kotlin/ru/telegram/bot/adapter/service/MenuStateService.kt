package ru.telegram.bot.adapter.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.repository.TransactionDraftRepository

@Service
class MenuStateService(
    private val chatContextRepository: ChatContextRepository,
    private val transactionDraftRepository: TransactionDraftRepository,
    private val searchContextRepository: SearchContextRepository
) {
    @Transactional
    fun resetToMainMenu(chatId: Long, currentStep: StepCode, token: String): Boolean {
        if (!chatContextRepository.advanceCallbackStep(chatId, currentStep, token, StepCode.MAIN_MENU, null)) return false
        resetToMainMenu(chatId)
        return true
    }

    @Transactional
    fun resetToMainMenu(chatId: Long) {
        chatContextRepository.clearDialogState(chatId)
        transactionDraftRepository.clearDialogState(chatId)
        searchContextRepository.clearDialogState(chatId)
        chatContextRepository.updateUserStep(chatId, StepCode.MAIN_MENU)
    }
}
