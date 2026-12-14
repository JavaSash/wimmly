<#ftl output_format="HTML">
<#if (data.field)??>
${data.field.prompt}
<#elseif data??>
<#assign item = data.item>
Номер: #${item.displayId?c}
Тип: ${item.type}
Категория: ${item.category}
Сумма: ${item.amount}
Дата: ${item.formattedDate}
<#if item.comment?has_content>
Комментарий: ${item.comment}
</#if>
<#else>
Черновик недоступен. Нажмите «Отменить» и откройте транзакцию заново через поиск.
</#if>