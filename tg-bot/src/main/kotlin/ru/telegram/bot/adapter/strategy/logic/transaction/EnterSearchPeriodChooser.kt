package ru.telegram.bot.adapter.strategy.logic.transaction

import org.springframework.stereotype.Component
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.exceptions.InvalidDateException
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.service.ErrorService
import ru.telegram.bot.adapter.strategy.logic.common.MessageChooser
import ru.telegram.bot.adapter.utils.Constants.Date.ZONE_OFFSET
import ru.telegram.bot.adapter.utils.parseDate
import ru.telegram.bot.adapter.utils.validatePeriod

@Component
class EnterSearchPeriodChooser(
    private val searchContextRepository: SearchContextRepository,
    private val errorService: ErrorService
) : MessageChooser {

    override fun execute(chatId: Long, message: Message) {
        val input = message.text?.trim().orEmpty()
        try {
            val startOfDay = parseDate(input)
            val from = searchContextRepository.findById(chatId)?.dateFrom

            if (from == null) {
                searchContextRepository.updatePeriod(chatId, from = startOfDay)
            } else {
                val end = startOfDay.atZone(ZONE_OFFSET)
                validatePeriod(from = from.atZone(ZONE_OFFSET), to = end)
                val toExclusive = end.plusDays(1).toInstant()
                searchContextRepository.updatePeriod(chatId, from = from, toExclusive = toExclusive)
            }
        } catch (exc: InvalidDateException) {
            errorService.logError(chatId = chatId, exc = exc, data = input, errorStep = StepCode.ENTER_SEARCH_PERIOD)
        }
    }
}
