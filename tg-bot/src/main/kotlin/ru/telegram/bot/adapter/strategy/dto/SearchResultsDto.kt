package ru.telegram.bot.adapter.strategy.dto

import ru.telegram.bot.adapter.dto.enums.SearchPageAction
import java.util.UUID

data class SearchResultsDto(
    val transactions: List<TransactionItem>,
    val page: Int,
    val hasNext: Boolean,
    val version: UUID = UUID.randomUUID()
) : DataModel

internal data class SearchPageCallback(val version: UUID, val page: Int, val action: SearchPageAction, val displayId: Long? = null)
