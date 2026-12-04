package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.strategy.stepper.common.Step

@Component
class SelectCategoryStep(
    private val chatContextRepository: ChatContextRepository,
    private val errorService: ErrorService = ErrorService(chatContextRepository)
) : Step {

    override fun getNextStep(chatId: Long): StepCode? {
        val context = chatContextRepository.getUser(chatId)
        val nextStep = when (context?.flowContext) {
            StepCode.ADD_INCOME.name, StepCode.ADD_EXPENSE.name -> StepCode.ENTER_AMOUNT // add transaction flow
            StepCode.SEARCH_TRANSACTIONS.name -> StepCode.SEARCH_TRANSACTIONS
            else -> null // todo error?
        }
        return errorService.resolveNextStep(context = context, onSuccessStep = nextStep)
    }
}