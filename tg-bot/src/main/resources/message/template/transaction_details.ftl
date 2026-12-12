<#ftl output_format="HTML">
Номер: #${data.displayId?c}
Тип: ${data.type}
Категория: ${data.category}
Сумма: ${data.amount}
Дата: ${data.formattedDate}
<#if data.comment?has_content>
Комментарий: ${data.comment}
</#if>
