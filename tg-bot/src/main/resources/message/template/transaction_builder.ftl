<#ftl output_format="HTML">
<b>Черновик транзакции</b>

Тип: ${data.type}
Категория: ${data.category}
Сумма: ${data.amount}
<#if data.formattedDate??>
Дата: ${data.formattedDate}
</#if>
<#if data.comment??>
Комментарий: ${data.comment}
</#if>
