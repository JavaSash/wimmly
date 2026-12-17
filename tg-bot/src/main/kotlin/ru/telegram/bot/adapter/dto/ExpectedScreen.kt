package ru.telegram.bot.adapter.dto

import ru.telegram.bot.adapter.dto.enums.StepCode

data class ExpectedScreen(val stepCode: StepCode, val token: String)
