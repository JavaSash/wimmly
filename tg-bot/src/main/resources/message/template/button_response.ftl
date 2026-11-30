<#ftl output_format="HTML">
Текст: ${data.text!''}
Ответ: <#if data.accept??>${data.accept?then("Да", "Нет")}<#else>нет ответа</#if>
Номер чата: ${data.chatId}
