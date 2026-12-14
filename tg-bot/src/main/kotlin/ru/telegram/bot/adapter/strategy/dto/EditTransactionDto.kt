package ru.telegram.bot.adapter.strategy.dto

import ru.telegram.bot.adapter.dto.EditTransactionField

data class EditTransactionDto(
    val item: TransactionItem,
    val categories: Map<String, String>,
    val field: EditTransactionField?
) : DataModel
