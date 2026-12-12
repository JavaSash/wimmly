package ru.telegram.bot.adapter.strategy.logic.transaction

import mu.KLogging
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.CallbackQuery
import ru.telegram.bot.adapter.dto.SearchDeleteStateCodec
import ru.telegram.bot.adapter.dto.enums.ExecuteStatus
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.event.TgConfirmSearchDeleteEvent
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.logic.common.CallbackChooser
import ru.telegram.bot.adapter.strategy.logic.common.hasInlineButton
import ru.telegram.bot.adapter.strategy.logic.common.inlineScreen
import ru.telegram.bot.adapter.utils.Constants.Button.NO
import ru.telegram.bot.adapter.utils.Constants.Button.YES

@Component
class AskDeleteTransactionChooser(
    private val chatContextRepository: ChatContextRepository
): CallbackChooser {

    companion object : KLogging()

    @Autowired
    private lateinit var publisher: ApplicationEventPublisher

    override fun executeGuarded(chatId: Long, callbackQuery: CallbackQuery): ExecuteStatus? {
        val flow = chatContextRepository.getUser(chatId)?.flowContext
        if (flow?.startsWith(SearchDeleteStateCodec.PREFIX) != true) return null

        val action = callbackQuery.data
        if ((action != YES && action != NO) || !callbackQuery.hasInlineButton()) return ExecuteStatus.NOTHING
        val source = callbackQuery.inlineScreen(chatId, StepCode.ASK_DELETE_TRANSACTION) ?: return ExecuteStatus.NOTHING
        publisher.publishEvent(TgConfirmSearchDeleteEvent(source, confirmed = action == YES))
        return ExecuteStatus.HANDLED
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