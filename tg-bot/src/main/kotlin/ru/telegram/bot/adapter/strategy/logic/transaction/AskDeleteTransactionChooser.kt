package ru.telegram.bot.adapter.strategy.logic.transaction

import mu.KLogging
import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.SearchDeleteStateCodec
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.service.SearchCardDeletionService
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser
import ru.telegram.bot.adapter.strategy.logic.common.hasInlineButton
import ru.telegram.bot.adapter.utils.Constants.Button.NO
import ru.telegram.bot.adapter.utils.Constants.Button.YES

@Component
class AskDeleteTransactionChooser(
    // TODO тут этот сервис нужен только для инкапсуляции логики?
    private val deletionService: SearchCardDeletionService,
    private val chatContextRepository: ChatContextRepository
): CallbackChooser {

    companion object : KLogging()

    override fun executeGuarded(chatId: Long, callbackQuery: CallbackQuery, pending: String): ExecuteStatus? {
        val flow = chatContextRepository.getUser(chatId)?.flowContext
        if (flow?.startsWith(SearchDeleteStateCodec.PREFIX) != true) return null

        val action = callbackQuery.data
        if ((action != YES && action != NO) || !callbackQuery.hasInlineButton()) return ExecuteStatus.NOTHING
        return deletionService.process(chatId, pending, confirmed = action == YES)
    }

    override fun execute(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus {
        logger.info { "$$$ AskDeleteTransactionChooser.message data: ${callbackQuery.data}" }
        return when (callbackQuery.data) {
            YES -> {
                chatContextRepository.updateAccept(chatId, true)
                ExecuteStatus.FINAL
            }

            NO -> {
                chatContextRepository.updateAccept(chatId, false)
                ExecuteStatus.FINAL
            }

            else -> ExecuteStatus.NOTHING
        }
    }
}