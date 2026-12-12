<#ftl output_format="HTML">
<b>Найденные транзакции</b>
<#if data.transactions?has_content>
<#if (data.page > 0) || data.hasNext>
Страница ${(data.page + 1)?c}
</#if>
<#else>
Транзакции не найдены.
</#if>