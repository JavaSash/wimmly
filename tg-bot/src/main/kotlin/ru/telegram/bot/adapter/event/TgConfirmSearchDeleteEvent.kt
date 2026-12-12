package ru.telegram.bot.adapter.event

data class TgConfirmSearchDeleteEvent(val source: InlineScreenCallback, val confirmed: Boolean)
