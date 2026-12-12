package ru.telegram.bot.adapter.dto

internal data class SearchDeleteState(val page: Int, val displayId: Long?)

internal object SearchDeleteStateCodec {

    const val PREFIX = "search-delete:"

    fun encode(state: SearchDeleteState): String =
        "$PREFIX${state.page}:${state.displayId?.toString().orEmpty()}"

    fun decode(flow: String?): SearchDeleteState? {
        if (flow == null || !flow.startsWith(PREFIX)) return null
        val parts = flow.removePrefix(PREFIX).split(':', limit = 2)
        if (parts.size != 2) return null
        val page = parts[0].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        if (parts[1].isEmpty()) return SearchDeleteState(page, displayId = null)
        val displayId = parts[1].toLongOrNull()?.takeIf { it > 0 } ?: return null
        return SearchDeleteState(page, displayId)
    }
}
