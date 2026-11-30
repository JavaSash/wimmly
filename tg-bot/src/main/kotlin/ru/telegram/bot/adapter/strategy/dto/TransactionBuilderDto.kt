package ru.telegram.bot.adapter.strategy.dto

data class TransactionBuilderDto(
    val type: String,
    val category: String,
    val amount: String,
    val formattedDate: String?,
    val comment: String?
) : DataModel
