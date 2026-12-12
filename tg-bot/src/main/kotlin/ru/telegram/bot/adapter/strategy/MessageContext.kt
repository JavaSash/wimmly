package ru.telegram.bot.adapter.strategy

import org.springframework.stereotype.Component
import ru.telegram.bot.adapter.dto.MessageModelDto
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.strategy.data.common.AbstractRepository
import ru.telegram.bot.adapter.strategy.data.common.PagedRepository
import ru.telegram.bot.adapter.strategy.dto.DataModel
import ru.telegram.bot.adapter.strategy.message.common.AbstractSendMessage
import ru.telegram.bot.adapter.strategy.message.AbstractSendPhoto

@Component
class MessageContext<T : DataModel>(
    private val sendMessages: Map<StepCode, AbstractSendMessage<T>>,
    private val sendPhotos: Map<StepCode, AbstractSendPhoto<T>>,
    private val abstractRepository: List<AbstractRepository<T>>
) {
    /**
     * Form message from Data Repository
     */
    fun getMessage(chatId: Long, stepCode: StepCode): MessageModelDto? =
        getMessage(chatId, stepCode, page = null)

    fun getMessage(chatId: Long, stepCode: StepCode, page: Int?): MessageModelDto? =
        renderMessage(chatId, stepCode) { getData(chatId, stepCode, page) }

    fun getMessage(chatId: Long, stepCode: StepCode, data: T): MessageModelDto? =
        renderMessage(chatId, stepCode) { data }

    private fun renderMessage(chatId: Long, stepCode: StepCode, loadData: () -> T?): MessageModelDto? {
        return sendMessages[stepCode]
            ?.takeIf { it.isPermitted(chatId) }
            ?.let {
                val data = loadData()
                MessageModelDto(
                    message = it.message(data),
                    inlineButtons = it.inlineButtons(chatId, data),
                    replyButtons = it.replyButtons(chatId, data)
                )
            }
    }

    fun getPhotoMessage(chatId: Long, stepCode: StepCode): MessageModelDto? {
        return sendPhotos[stepCode]
            ?.takeIf { it.isPermitted(chatId) }
            ?.let {
                val data = getData(chatId, stepCode)
                MessageModelDto(
                    message = it.message(data),
                    inlineButtons = it.inlineButtons(chatId, data),
                    file = it.file(data)
                )
            }
    }

    /**
     * Get T: DataModel from DataRepository: AbstractRepository
     */
    private fun getData(chatId: Long, stepCode: StepCode, page: Int? = null): T? {
        val repository = abstractRepository.firstOrNull { it.isAvailableForCurrentStep(stepCode) } ?: return null
        if (page == null) return repository.getData(chatId)
        check(repository is PagedRepository<T>) { "Pagination is unavailable for step $stepCode" }
        return repository.getPage(chatId, page)
    }
}
