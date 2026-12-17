package ru.telegram.bot.adapter.repository

import mu.KLogging
import org.jooq.DSLContext
import org.springframework.stereotype.Repository
import ru.telegram.bot.adapter.domain.tables.tables.ChatContext.Companion.CHAT_CONTEXT
import ru.telegram.bot.adapter.domain.tables.tables.pojos.ChatContext
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.dto.enums.StepType
/*
todo iml with upd all needed fields
 */
@Repository
class ChatContextRepository(private val dslContext: DSLContext) {

    companion object : KLogging()

    // Проверка на существование пользователя в базе. Нужно 1 раз для команды /start
    fun isUserExist(chatId: Long): Boolean {
        return dslContext.selectCount().from(CHAT_CONTEXT)
            .where(CHAT_CONTEXT.ID.eq(chatId)).fetchOneInto(Int::class.java) == 1
    }

    // Создание пользователя для команды /start
    fun createUser(chatId: Long): ChatContext {
        val record = dslContext.newRecord(
            CHAT_CONTEXT, ChatContext(
                id = chatId,
                stepCode = StepCode.START.toString()
            )
        )
        record.store()
        return record.into(ChatContext::class.java)
    }

    // получить информацию о пользователе
    fun getUser(chatId: Long): ChatContext? =
        dslContext.selectFrom(CHAT_CONTEXT).where(CHAT_CONTEXT.ID.eq(chatId)).fetchOneInto(ChatContext::class.java)

    // Обновление этапа в боте
    fun updateUserStep(chatId: Long, stepCode: StepCode): ChatContext {
        val update = dslContext.update(CHAT_CONTEXT).set(CHAT_CONTEXT.STEP_CODE, stepCode.toString())
        if (stepCode.type == StepType.INLINE_KEYBOARD_MARKUP) {
            update.setNull(CHAT_CONTEXT.TEXT)
        }
        // TODO привязка к конкретному флоу
        if (stepCode == StepCode.SEARCH_RESULTS) update.setNull(CHAT_CONTEXT.PREV_STEP)
        return update
            .where(CHAT_CONTEXT.ID.eq(chatId)).returning().fetchOne()!!.into(ChatContext::class.java)
    }

    // Обновление данных пришедших от кнопок
    fun updateAccept(chatId: Long, accept: Boolean?) {
        dslContext.update(CHAT_CONTEXT)
            .set(CHAT_CONTEXT.ACCEPT, accept)
            .where(CHAT_CONTEXT.ID.eq(chatId)).execute()
    }
// todo можно просто через updateAccept()
    fun updateReservedAccept(chatId: Long, stepCode: StepCode, token: String, accept: Boolean): Boolean =
        dslContext.update(CHAT_CONTEXT)
            .set(CHAT_CONTEXT.ACCEPT, accept)
            .where(CHAT_CONTEXT.ID.eq(chatId))
            .and(CHAT_CONTEXT.STEP_CODE.eq(stepCode.name))
            .and(CHAT_CONTEXT.TEXT.eq(token))
            .and(CHAT_CONTEXT.ACCEPT.isNull)
            .execute() == 1

    fun updateText(chatId: Long, txt: String?) {
        dslContext.update(CHAT_CONTEXT)
            .set(CHAT_CONTEXT.TEXT, txt)
            .where(CHAT_CONTEXT.ID.eq(chatId)).execute()
    }

    fun consumeTransactionPreview(chatId: Long, token: String): Boolean =
        consumeCallback(chatId = chatId, stepCode = StepCode.TRANSACTION_BUILDER, token = token)
    // todo кажется этот метод слишком сужает свой назначение, можно использовать более общий метод, а передачей параметров в него регулировать нюансы конкретного флоу
    fun claimIdleDialog(chatId: Long): Boolean =
        dslContext.update(CHAT_CONTEXT)
            .set(CHAT_CONTEXT.FLOW_CONTEXT, StepCode.TRANSACTION_CARD.name)
            .set(CHAT_CONTEXT.PREV_STEP, StepCode.MAIN_MENU.name)
            .where(CHAT_CONTEXT.ID.eq(chatId))
            .and(CHAT_CONTEXT.FLOW_CONTEXT.isNull)
            .and(CHAT_CONTEXT.STEP_CODE.isNull.or(CHAT_CONTEXT.STEP_CODE.`in`(
                StepCode.MAIN_MENU.name, StepCode.REPORTS.name
            )))
            .execute() == 1

    fun consumeCallback(chatId: Long, stepCode: StepCode, token: String): Boolean =
        replaceCallbackToken(chatId, stepCode, token, null)

    fun replaceCallbackToken(chatId: Long, stepCode: StepCode, expected: String?, replacement: String?): Boolean =
        dslContext.update(CHAT_CONTEXT)
            .set(CHAT_CONTEXT.TEXT, replacement)
            .where(CHAT_CONTEXT.ID.eq(chatId))
            .and(CHAT_CONTEXT.STEP_CODE.eq(stepCode.name))
            .and(if (expected == null) CHAT_CONTEXT.TEXT.isNull else CHAT_CONTEXT.TEXT.eq(expected))
            .execute() == 1
    // todo кажется этот метод слишком сужает свой назначение, можно использовать более общий метод, а передачей параметров в него регулировать нюансы конкретного флоу
    fun advanceCallbackStep(chatId: Long, currentStep: StepCode, token: String, nextStep: StepCode): Boolean {
        val update = dslContext.update(CHAT_CONTEXT)
            .set(CHAT_CONTEXT.STEP_CODE, nextStep.name)
        // todo условия слишком привязаны к текущим бизнес-процессам, а должны быть гибкими и регулироваться не на этом уровне
        if (currentStep == StepCode.SEARCH_RESULTS && nextStep == StepCode.TRANSACTION_CARD) {
            update.set(CHAT_CONTEXT.PREV_STEP, currentStep.name)
        } else if (nextStep == StepCode.SEARCH_RESULTS) {
            update.setNull(CHAT_CONTEXT.PREV_STEP)
        }
        return update.where(CHAT_CONTEXT.ID.eq(chatId))
            .and(CHAT_CONTEXT.STEP_CODE.eq(currentStep.name))
            .and(CHAT_CONTEXT.TEXT.eq(token))
            .execute() == 1
    }

    fun updateReservedFlow(chatId: Long, stepCode: StepCode, token: String, flow: String?, expectedFlow: String? = null): Boolean {
        val update = dslContext.update(CHAT_CONTEXT)
            .set(CHAT_CONTEXT.FLOW_CONTEXT, flow)
            .where(CHAT_CONTEXT.ID.eq(chatId))
            .and(CHAT_CONTEXT.STEP_CODE.eq(stepCode.name))
            .and(CHAT_CONTEXT.TEXT.eq(token))
        if (expectedFlow != null) update.and(CHAT_CONTEXT.FLOW_CONTEXT.eq(expectedFlow))
        return update.execute() == 1
    }

    fun updateErrorMsgAndErrorStep(chatId: Long, errorMsg: String, errorStep: StepCode) {
        dslContext.update(CHAT_CONTEXT)
            .set(CHAT_CONTEXT.ERROR_MSG, errorMsg)
            .set(CHAT_CONTEXT.ERROR_STEP, errorStep.toString())
            .where(CHAT_CONTEXT.ID.eq(chatId)).execute()
    }
// todo можно оставить 1 метод обновления флоу
    fun updateFlowContext(chatId: Long, flow: String, expectedFlow: String? = null): Boolean {
        val update = dslContext.update(CHAT_CONTEXT)
            .set(CHAT_CONTEXT.FLOW_CONTEXT, flow)
            .where(CHAT_CONTEXT.ID.eq(chatId))
        if (expectedFlow != null) update.and(CHAT_CONTEXT.FLOW_CONTEXT.eq(expectedFlow))
        return update.execute() == 1
    }

    fun clearDialogState(chatId: Long) {
        dslContext.update(CHAT_CONTEXT)
            .setNull(CHAT_CONTEXT.STEP_CODE)
            .setNull(CHAT_CONTEXT.PREV_STEP)
            .setNull(CHAT_CONTEXT.TEXT)
            .setNull(CHAT_CONTEXT.ACCEPT)
            .setNull(CHAT_CONTEXT.FLOW_CONTEXT)
            .setNull(CHAT_CONTEXT.ERROR_MSG)
            .setNull(CHAT_CONTEXT.ERROR_STEP)
            .where(CHAT_CONTEXT.ID.eq(chatId))
            .execute()
    }

    fun clearErrorData(chatId: Long) {
        dslContext.update(CHAT_CONTEXT)
            .setNull(CHAT_CONTEXT.ERROR_MSG)
            .setNull(CHAT_CONTEXT.ERROR_STEP)
            .where(CHAT_CONTEXT.ID.eq(chatId))
            .execute()
    }
}
