package ru.telegram.bot.adapter.utils

import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

object Constants {

    object Transaction {
        const val INCOME = "INCOME"
        const val INCOME_RU = "Доход"
        const val EXPENSE = "EXPENSE"
        const val EXPENSE_RU = "Расход"
        const val UNKNOWN_CATEGORY = "Неизвестная категория"
        const val COMMENT_MAX_LENGTH = 50
        val MAX_AMOUNT = "99999999999999999.99".toBigDecimal() // DECIMAL(19, 2)
        const val MAX_TRX_ID = Int.MAX_VALUE
        val DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        val FLEXIBLE_DATE_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("d.M.uuuu")
                .withResolverStyle(ResolverStyle.STRICT)
        val INTERVAL_PATTERN = Regex("""(\d{2}\.\d{2}\.\d{4})-(\d{2}\.\d{2}\.\d{4})""")
    }

    object Button {
        const val YES = "Да"
        const val NO = "Нет"
    }

    object Date {
        val ZONE_OFFSET = ZoneOffset.UTC
    }
}
