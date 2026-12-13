package ru.telegram.bot.adapter.dto

internal data class SearchSelection(val page: Int, val displayId: Long? = null) {
    fun encode(): String = "selection:$page:" + (displayId ?: "")

    companion object {
        fun decode(flow: String?): SearchSelection? {
            if (flow == null || !flow.startsWith("selection:")) return null
            val parts = flow.split(':')
            if (parts.size != 3) return null
            val page = parts[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
            if (parts[2].isEmpty()) return SearchSelection(page)
            val id = parts[2].toLongOrNull()?.takeIf { it > 0 } ?: return null
            return SearchSelection(page, id)
        }
    }
}
