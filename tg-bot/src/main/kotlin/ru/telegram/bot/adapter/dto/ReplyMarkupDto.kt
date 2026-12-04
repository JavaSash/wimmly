package ru.telegram.bot.adapter.dto

data class ReplyMarkupDto(
    val requestContact: Boolean,
    val text: String,
    val rowPos: Int? = null
)