package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.EditTransactionState
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.stepper.common.NavigableStep

@Component
internal class EditTransactionStep(private val contextRepository: ChatContextRepository) : NavigableStep {
    // TODO На ревью релиза проверить завершение обработки текста без автоматического перехода.
    override fun getNextStep(chatId: Long): StepCode? = null

    // TODO привязка условий к конкретной бизнес-логике, могут быть сложности при добавлении новых флоу
    override fun getPrevStep(chatId: Long): StepCode? {
        val user = contextRepository.getUser(chatId) ?: return null
        if (user.prevStep != null && user.prevStep != StepCode.SEARCH_RESULTS.name) return null
        val state = EditTransactionState.decode(user.flowContext.orEmpty())
        return state.searchPage?.let { StepCode.SEARCH_RESULTS }
    }
}
