package ru.telegram.bot.adapter.event

class TgInlineMessageSentEvent(
    val chatId: Long,
    val messageId: Int,
    // todo посмотреть подробнее как используем токен, отказаться или вынести логику работы в отдельный компонент
    val token: String = messageId.toString()
)
