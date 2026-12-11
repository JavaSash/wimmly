package ru.telegram.bot.adapter.event

import ru.telegram.bot.adapter.dto.enums.StepCode

data class InlineScreenCallback(
    val chatId: Long,
    val callbackId: String,
    val messageId: Int,
    val step: StepCode,
    val token: String
)