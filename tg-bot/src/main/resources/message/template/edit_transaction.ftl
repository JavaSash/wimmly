<#ftl output_format="HTML">
<#if data??>
Номер: #${data.displayId?c}
Тип: ${data.type}
Категория: ${data.category}
Сумма: ${data.amount}
Дата: ${data.formattedDate}
<#if data.comment?has_content>
Комментарий: ${data.comment}
</#if>
<#else>
Введите номер транзакции. Его можно узнать через «Найти транзакции» в главном меню
</#if>