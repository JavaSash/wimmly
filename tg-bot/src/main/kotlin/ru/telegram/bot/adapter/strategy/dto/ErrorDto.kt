package ru.telegram.bot.adapter.strategy.dto

import ru.telegram.bot.adapter.utils.Constants.Transaction.COMMENT_MAX_LENGTH
import ru.telegram.bot.adapter.utils.Constants.Transaction.MAX_AMOUNT

data class ErrorDto(
    val errorMsg: String
): DataModel

enum class BotErrors(val msg: String) {
    // Date errors
    INVALID_DATE("Введите корректную дату в формате ДД.ММ.ГГГГ или Д.М.ГГГГ"),
    FUTURE_DATE("Дата не может быть в будущем"),
    NOT_UNIX_DATE("Дата должна быть не раньше 01.01.1970"),
    END_BEFORE_START_DATE("Конечная дата не может быть раньше начальной"),

    // Number errors
    INVALID_AMOUNT("❌ Некорректная сумма или выражение. Введите, например, 1500 или (100 + 200) * 3. " +
        "Доступны +, -, *, /, \\, : и круглые скобки. Попробуйте ещё раз."),
    AMOUNT_DIVISION_BY_ZERO("На ноль делить нельзя. Исправьте выражение и попробуйте ещё раз."),
    AMOUNT_EXPRESSION_TOO_COMPLEX("Выражение слишком длинное или сложное. Сократите его и попробуйте ещё раз."),
    AMOUNT_SHOULD_BE_POSITIVE("Сумма после округления должна быть больше нуля"),
    AMOUNT_SHOULD_BE_SMALLER("Сумма не должна превышать $MAX_AMOUNT"),
    TRX_ID_NOT_NUMBER("Номер транзакции должен быть числом"),

    // String errors
    TOO_LONG_COMMENT("Комментарий должен быть короче $COMMENT_MAX_LENGTH символов"),

    // Logic errors
    TRX_ID_NOT_EXIST("Нет транзакции с таким номером"),

    UNKNOWN("Пу-пу-пу. Вы что-то нажали и всё сломалось.\nОткройте главное меню командой /menu и попробуйте снова")
}
