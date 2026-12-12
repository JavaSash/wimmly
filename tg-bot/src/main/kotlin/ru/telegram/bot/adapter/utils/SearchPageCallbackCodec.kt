package ru.telegram.bot.adapter.utils

import ru.telegram.bot.adapter.dto.enums.SearchPageAction
import ru.telegram.bot.adapter.strategy.dto.SearchPageCallback
import java.util.UUID

internal object SearchPageCallbackCodec {

    const val PREFIX = "sp:"

    fun encode(callback: SearchPageCallback): String =
        "$PREFIX${callback.version}:${callback.page}:${callback.displayId?.toString(36) ?: callback.action.name}"

    fun token(callback: SearchPageCallback, messageId: Int): String =
        "$messageId:${callback.version}:${callback.page}"

    fun parse(data: String?): SearchPageCallback? {
        if (data == null || !data.startsWith(PREFIX)) return null
        val parts = data.removePrefix(PREFIX).split(':')
        if (parts.size != 3) return null
        val version = runCatching { UUID.fromString(parts[0]) }.getOrNull() ?: return null
        val page = parts[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val action = SearchPageAction.entries.firstOrNull { it.name == parts[2] }
        if (action == SearchPageAction.OPEN) return null
        if (action != null) return SearchPageCallback(version, page, action)
        val displayId = parts[2].toLongOrNull(36)?.takeIf { it > 0 && it.toString(36) == parts[2] } ?: return null
        return SearchPageCallback(version, page, SearchPageAction.OPEN, displayId)
    }
}
