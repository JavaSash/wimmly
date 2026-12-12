package ru.telegram.bot.adapter.event

data class TgEditSearchCardEvent(val source: InlineScreenCallback, val page: Int, val displayId: Long)
