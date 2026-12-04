package ru.telegram.bot.adapter.strategy.dto

import ru.telegram.bot.adapter.dto.enums.StepCode

data class ShowTransactionsDto(
    val transactions: List<TransactionItem>,
    val flow: StepCode? = null,
): DataModel

data class TransactionItem(
    val displayId: Long,
    val formattedDate: String,
    val category: String,
    val type: String,
    val amount: String,
    val comment: String?
) : DataModel
