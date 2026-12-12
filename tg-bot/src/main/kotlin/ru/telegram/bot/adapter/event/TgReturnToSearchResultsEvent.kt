package ru.telegram.bot.adapter.event

data class TgReturnToSearchResultsEvent(val source: InlineScreenCallback, val save: Boolean)
