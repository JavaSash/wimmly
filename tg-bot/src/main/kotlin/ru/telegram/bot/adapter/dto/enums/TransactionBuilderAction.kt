package ru.telegram.bot.adapter.dto.enums

enum class TransactionBuilderAction(val label: String, val nextStep: StepCode) {
    DATE("ввести дату", StepCode.ENTER_DATE),
    COMMENT("ввести комментарий", StepCode.ENTER_COMMENT),
    DONE("готово", StepCode.CREATE_TRANSACTION);

    companion object {
        const val CALLBACK_PREFIX = "trx:"
    }

    fun callbackData(token: String): String = "$CALLBACK_PREFIX$name:$token"
}
