package ru.telegram.bot.adapter.strategy.dto

data class SearchTransactionsDto(
    val period: String?,
    val category: String?
) : DataModel
