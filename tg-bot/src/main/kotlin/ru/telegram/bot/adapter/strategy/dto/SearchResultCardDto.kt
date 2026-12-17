package ru.telegram.bot.adapter.strategy.dto

import ru.telegram.bot.adapter.dto.budget.TransactionRs
import java.util.*

data class SearchResultCardDto(
    val transaction: TransactionRs,
    val page: Int,
    val from: String?,
    // todo для чего версия?
    val version: UUID = UUID.randomUUID()
) : DataModel
