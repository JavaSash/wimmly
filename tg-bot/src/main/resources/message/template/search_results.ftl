<#ftl output_format="HTML">
<b>Найденные транзакции</b>
Страница ${(data.page + 1)?c}

<#list data.transactions as tx>
#${tx.displayId?c} · ${tx.formattedDate} · ${tx.category} · <#if tx.type == "EXPENSE">−<#else>+</#if>${tx.amount}
<#else>
Транзакции не найдены.
</#list>