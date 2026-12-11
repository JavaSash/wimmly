package ru.telegram.bot.adapter.event

class TgInlineMessageSentEvent(val chatId: Long, val messageId: Int, val searchToken: String? = null)
