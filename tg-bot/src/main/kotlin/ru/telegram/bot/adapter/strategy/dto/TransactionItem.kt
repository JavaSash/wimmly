package ru.telegram.bot.adapter.strategy.dto

data class TransactionItem(
    val displayId: Long,
    val formattedDate: String,
    val category: String,
    val type: String,
    val amount: String,
    val comment: String?
) : DataModel // todo возможно наследование не актуально
