package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.stepper.common.NavigableStep

@Component
internal class EditTransactionStep(
    private val contextRepository: ChatContextRepository,
    private val errorService: ErrorService
) : NavigableStep {
    // TODO На ревью релиза проверить завершение обработки текста без автоматического перехода.
    override fun getNextStep(chatId: Long): StepCode = errorService.resolveNextStep(chatId, StepCode.EDIT_TRANSACTION)

    // TODO привязка условий к конкретной бизнес-логике, могут быть сложности при добавлении новых флоу
    override fun getPrevStep(chatId: Long): StepCode? {
        return when (contextRepository.getUser(chatId)?.prevStep) {
            StepCode.SEARCH_RESULTS.name -> StepCode.SEARCH_RESULTS
            StepCode.MAIN_MENU.name -> StepCode.MENU
            else -> null
        }
    }
}
