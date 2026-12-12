package ru.telegram.bot.adapter.dto.enums

/**
 * носит информацию о типе сообщения, о шаге и прочую системную информацию
 * Тип (Простой текст или текст с кнопками) и botPause - остановить переход на новый этап для принятия решения пользователем
 * Когда мы выбираем ту или иную команду формируется сообщение, которое отправляется пользователю.
 * Иногда нужно отправить несколько сообщений подряд. Например START и затем USER_INFO.
 * botPause нужен в первую очередь, чтобы проинформировать пользователя о необходимости принятия решений.
 * Некоторые сообщения приходят с кнопками. Для этого и нужен енум StepType
 */
enum class StepCode(val type: StepType, val botPause: Boolean) {
    // Common
    START(StepType.SEND_MESSAGE, false),
    MENU(StepType.NO_MESSAGE, false),
    MAIN_MENU(StepType.REPLY_KEYBOARD_MARKUP, true),
    REPORTS(StepType.REPLY_KEYBOARD_MARKUP, true),
    HELP(StepType.SEND_MESSAGE, false),
    INFO(StepType.SEND_MESSAGE, false),
    COMMANDS(StepType.SEND_MESSAGE, false),
    FINAL(StepType.NO_MESSAGE, false),
    ERROR(StepType.SEND_MESSAGE, false),
//    NOT_SUPPORTED(StepType.SEND_MESSAGE, false), // todo impl

    // Report
    BALANCE(StepType.SEND_MESSAGE, false),
    REPORT_TODAY(StepType.SEND_MESSAGE, false),
    REPORT_WEEK(StepType.SEND_MESSAGE, false),
    REPORT_MONTH(StepType.SEND_MESSAGE, false),
    REPORT_YEAR(StepType.SEND_MESSAGE, false),

    // Transaction
    ADD_INCOME(StepType.SEND_MESSAGE, false),
    ADD_EXPENSE(StepType.SEND_MESSAGE, false),
    SELECT_CATEGORY(StepType.INLINE_KEYBOARD_MARKUP, true), // с кнопками для выбора категории
    ENTER_AMOUNT(StepType.SEND_MESSAGE, true), // ожидаем ввода суммы
    TRANSACTION_BUILDER(StepType.INLINE_KEYBOARD_MARKUP, true),
    ASK_DATE(StepType.INLINE_KEYBOARD_MARKUP, true),
    ENTER_DATE(StepType.SEND_MESSAGE, true),
    ASK_COMMENT(StepType.INLINE_KEYBOARD_MARKUP, true),
    ENTER_COMMENT(StepType.SEND_MESSAGE, true), // ожидаем ввода комментария
    CREATE_TRANSACTION(StepType.NO_MESSAGE, false),
    TRANSACTION_CREATED(StepType.INLINE_KEYBOARD_MARKUP, false),
    TRANSACTION_CARD(StepType.NO_MESSAGE, true),
    SEARCH_TRANSACTIONS(StepType.INLINE_KEYBOARD_MARKUP, true),
    ENTER_SEARCH_PERIOD(StepType.SEND_MESSAGE, true),
    ASK_TRANSACTION_TYPE(StepType.INLINE_KEYBOARD_MARKUP, true),
    SEARCH_RESULT_CARD(StepType.INLINE_KEYBOARD_MARKUP, true),
    SEARCH_RESULTS(StepType.INLINE_KEYBOARD_MARKUP, true),
    SHOW_TRANSACTIONS(StepType.SEND_MESSAGE, false),
    EDIT_TRANSACTION(StepType.INLINE_KEYBOARD_MARKUP, true),
    DELETE_TRANSACTION(StepType.NO_MESSAGE, false), // Только flowContext для удаления из карточки созданной транзакции
    ASK_DELETE_TRANSACTION(StepType.INLINE_KEYBOARD_MARKUP, true),
    REMOVE_TRANSACTION(StepType.NO_MESSAGE, false),
    TRANSACTION_REMOVED(StepType.SEND_MESSAGE, false),

    // not used
//    SETTINGS(StepType.INLINE_KEYBOARD_MARKUP, true),
    BUTTON_RESPONSE(StepType.SEND_MESSAGE, true),
    ACCESS(StepType.SEND_MESSAGE, true),
    PHOTO(StepType.SEND_PHOTO, true),
    PHOTO_BUTTON(StepType.SEND_PHOTO, true),
    AWAIT(StepType.SEND_MESSAGE, false),
    CONTACT(StepType.SEND_MESSAGE, true)
}

enum class StepType {
    /**
     * Simple msg
     */
    SEND_MESSAGE,

    /**
     * Msg with button
     */
    INLINE_KEYBOARD_MARKUP,

    /**
     * Msg with photo
     */
    SEND_PHOTO,

    /**
     * Msg with keyboard
     */
    REPLY_KEYBOARD_MARKUP,
    NO_MESSAGE
}
