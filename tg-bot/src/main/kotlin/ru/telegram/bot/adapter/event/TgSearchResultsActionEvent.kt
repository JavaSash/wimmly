package ru.telegram.bot.adapter.event

import ru.telegram.bot.adapter.dto.enums.SearchTransition

data class TgSearchResultsActionEvent(val source: InlineScreenCallback, val action: SearchTransition, val page: Int)
