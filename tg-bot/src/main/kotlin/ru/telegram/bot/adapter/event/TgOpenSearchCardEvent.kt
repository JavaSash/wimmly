package ru.telegram.bot.adapter.event

data class TgOpenSearchCardEvent(val source: InlineScreenCallback, val page: Int, val displayId: Long)
