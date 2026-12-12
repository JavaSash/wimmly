package ru.telegram.bot.adapter.strategy.dto

import ru.telegram.bot.adapter.dto.budget.TransactionRs
import java.util.UUID

data class SearchResultCardDto(
    val transaction: TransactionRs,
    val page: Int,
    val version: UUID = UUID.randomUUID()
) : DataModel
