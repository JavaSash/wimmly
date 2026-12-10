<#ftl output_format="HTML">
📋 <b>Найденные транзакции</b>

<#if data.data.transactions?has_content>
    <#list data.data.transactions as tx>
        #${tx.displayId} [${tx.formattedDate}] ${tx.category}: ${tx.amount} <#if tx.comment??>💬 ${tx.comment}</#if>
    </#list>
<#else>
    😕 Транзакций не найдено
</#if>
