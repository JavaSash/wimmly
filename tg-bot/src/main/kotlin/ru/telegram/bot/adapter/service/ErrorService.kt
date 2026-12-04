package ru.telegram.bot.adapter.service

import mu.KLogging
import org.springframework.stereotype.Service
import ru.telegram.bot.adapter.domain.tables.tables.pojos.ChatContext
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.exceptions.ValidationException
import ru.telegram.bot.adapter.repository.ChatContextRepository
import ru.telegram.bot.adapter.strategy.dto.BotErrors

@Service
class ErrorService(private val chatContextRepository: ChatContextRepository) {

    companion object : KLogging()

    fun logError(chatId: Long, exc: Throwable, data: String?, errorStep: StepCode) {
        val errMsg = formErrorMsg(exc)
        logger.error { "$$$ [ErrorService] Error on step $errorStep with cause: $errMsg and type ${exc.javaClass} for input: $data " }
        chatContextRepository.updateErrorMsgAndErrorStep(
            chatId = chatId,
            errorMsg = errMsg,
            errorStep = errorStep // Чтобы вернуться на шаг возникновения ошибки после отправки инфы по ошибке пользователю
        )
    }

    fun getStepBeforeError(chatId: Long): StepCode? {
        val errorStep = chatContextRepository.getUser(chatId)?.errorStep
        if (errorStep == null) {
            logger.error { "$$$ Step before error is null" }
            return null // todo throw exc to parse to BotErrors.UNKNOWN.msg?
        }
        logger.info { "$$$ [ErrorService] Before error step is: $errorStep" }
        chatContextRepository.clearErrorData(chatId)
        return StepCode.valueOf(errorStep)
    }

    fun resolveNextStep(chatId: Long, onSuccessStep: StepCode): StepCode {
        val context = chatContextRepository.getUser(chatId)
        return resolveNextStep(context = context, onSuccessStep = onSuccessStep) ?: onSuccessStep
    }

    fun resolveNextStep(context: ChatContext?, onSuccessStep: StepCode?): StepCode? {
        logger.info { "$$$ [ErrorService] Choose next step for user data: $context" }
        return if (context?.errorMsg == null && context?.errorStep == null) onSuccessStep
        else StepCode.ERROR
    }

    private fun formErrorMsg(exc: Throwable) = when (exc) {
        is ValidationException -> exc.message!!
        else -> BotErrors.UNKNOWN.msg
    }
}
