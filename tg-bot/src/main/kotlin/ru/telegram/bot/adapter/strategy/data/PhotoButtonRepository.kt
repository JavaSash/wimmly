package ru.telegram.bot.adapter.strategy.data

import org.springframework.stereotype.Repository
import ru.telegram.bot.adapter.strategy.data.common.AbstractRepository
import ru.telegram.bot.adapter.strategy.dto.PhotoButtonDto

@Repository
class PhotoButtonRepository : AbstractRepository<PhotoButtonDto>() {

    override fun getData(chatId: Long): PhotoButtonDto {
        return PhotoButtonDto(
            chatId = chatId,
            url = "https://api.dub.co/qr?url=google.com",
            buttons = listOf("Кнопка 1", "Кнопка 2")
        )
    }
}
