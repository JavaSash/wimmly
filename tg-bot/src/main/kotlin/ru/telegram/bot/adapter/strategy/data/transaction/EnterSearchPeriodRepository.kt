package ru.telegram.bot.adapter.strategy.data.transaction

import org.springframework.stereotype.Repository
import ru.telegram.bot.adapter.repository.SearchContextRepository
import ru.telegram.bot.adapter.strategy.data.common.AbstractRepository
import ru.telegram.bot.adapter.strategy.dto.EnterSearchPeriodDto

@Repository
class EnterSearchPeriodRepository(
    private val searchContextRepository: SearchContextRepository
) : AbstractRepository<EnterSearchPeriodDto>() {

    override fun getData(chatId: Long): EnterSearchPeriodDto {
        val context = searchContextRepository.findById(chatId)
        return EnterSearchPeriodDto(awaitingEndDate = context?.dateFrom != null && context.dateTo == null)
    }
}
