package ru.telegram.bot.adapter.strategy.message.transaction

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.service.MessageWriter
import ru.telegram.bot.adapter.strategy.dto.EnterSearchPeriodDto
import ru.telegram.bot.adapter.strategy.message.common.AbstractSendMessage

@Component
class EnterSearchPeriodMessage(messageWriter: MessageWriter) : AbstractSendMessage<EnterSearchPeriodDto>(messageWriter)
