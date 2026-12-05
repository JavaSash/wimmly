package ru.telegram.bot.adapter.utils

import ru.telegram.bot.adapter.domain.tables.tables.pojos.TransactionDraft
import ru.telegram.bot.adapter.dto.budget.TransactionRq

fun TransactionDraft.toRequest(): TransactionRq =
    TransactionRq(
        type = this.type!!,
        userId = this.chatId.toString(),
        category = this.category!!,
        amount = this.amount!!,
        comment = this.comment,
        date = this.date
    )