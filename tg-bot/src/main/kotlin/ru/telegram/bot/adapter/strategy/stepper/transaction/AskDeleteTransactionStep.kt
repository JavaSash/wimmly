package ru.telegram.bot.adapter.strategy.stepper.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.SearchDeleteStateCodec
import ru.telegram.bot.adapter.dto.SearchSelection
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.stepper.common.NavigableStep

@Component
internal class AskDeleteTransactionStep(
    private val chatContextRepository: ChatContextRepository
) : NavigableStep {
    // TODO часть проверок тут излишня при правильном построении бизнес-логики
    override fun getPrevStep(chatId: Long): StepCode? {
        val user = chatContextRepository.getUser(chatId) ?: return null
        if (user.prevStep != null && user.prevStep != StepCode.SEARCH_RESULTS.name) return null
        val id = SearchSelection.decode(user.flowContext)?.displayId ?: SearchDeleteStateCodec.decode(user.flowContext)?.displayId
        return id?.let { StepCode.TRANSACTION_CARD }
    }
    // TODO часть проверок тут излишня при правильном построении бизнес-логики
    override fun getNextStep(chatId: Long): StepCode? {
        val user = chatContextRepository.getUser(chatId)
        val deletion = SearchDeleteStateCodec.decode(user?.flowContext)
        if (deletion != null) return if (deletion.displayId == null) StepCode.SEARCH_RESULTS else null
        if (user?.flowContext != StepCode.DELETE_TRANSACTION.name) return null
        return when (user.accept) {
            true -> StepCode.REMOVE_TRANSACTION
            false -> StepCode.MENU
            else -> null // todo ERROR step?
        }
    }
}