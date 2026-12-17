<#if data??>
    ✅ <b>Проверьте данные:</b>

    <#if data.type == "INCOME">
        📈 <b>Доход</b>
    <#else>
        📉 <b>Расход</b>
    </#if>

    Категория: ${data.category!''}
    Сумма: <b>${data.amount!''} ₽</b>
    <#if data.comment?? && data.comment != "">
        Комментарий: ${data.comment}
    </#if>

    Всё верно?
<#else>
    Подтверждение транзакции
</#if>