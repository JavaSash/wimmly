package ru.telegram.bot.adapter.event

data class TgDeleteSearchCardEvent(val source: InlineScreenCallback, val page: Int, val displayId: Long)
