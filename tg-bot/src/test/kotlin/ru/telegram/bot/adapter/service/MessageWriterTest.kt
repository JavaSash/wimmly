package ru.telegram.bot.adapter.service

import freemarker.template.Configuration
import freemarker.template.Template
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.*
import org.springframework.web.servlet.view.freemarker.FreeMarkerConfigurer
import ru.telegram.bot.adapter.TestConstants.Chat.CHAT_ID
import ru.telegram.bot.adapter.config.FreemarkerConfig
import ru.telegram.bot.adapter.dto.MarkupDataDto
import ru.telegram.bot.adapter.dto.enums.StepCode
import ru.telegram.bot.adapter.strategy.dto.EnterSearchPeriodDto
import ru.telegram.bot.adapter.strategy.dto.SearchTransactionsDto
import ru.telegram.bot.adapter.strategy.dto.ShowTransactionsDto
import ru.telegram.bot.adapter.strategy.message.transaction.SearchTransactionsMessage
import ru.telegram.bot.adapter.strategy.message.transaction.ShowTransactionsMessage
import java.io.StringWriter

@ExtendWith(MockitoExtension::class)
class MessageWriterTest {

    @Mock
    lateinit var freeMarkerConfigurer: FreeMarkerConfigurer

    @Mock
    lateinit var configuration: Configuration

    @Mock
    lateinit var template: Template

    @InjectMocks
    lateinit var messageWriter: MessageWriter

    @Test
    fun `process should render template with data`() {
        val step = StepCode.START
        val model = mapOf("name" to "John")

        whenever(freeMarkerConfigurer.configuration).thenReturn(configuration)
        whenever(configuration.getTemplate("start.ftl")).thenReturn(template)

        doAnswer {
            val writer = it.getArgument<StringWriter>(1)
            writer.write("rendered text")
            null
        }.whenever(template).process(any(), any())

        val result = messageWriter.process(step, model)

        val dataCaptor = argumentCaptor<Map<String, Any>>()
        val writerCaptor = argumentCaptor<StringWriter>()

        verify(template).process(dataCaptor.capture(), writerCaptor.capture())

        assertAll(
            { assertEquals("rendered text", result) },
            { assertTrue(dataCaptor.firstValue.containsKey("data")) },
            { assertEquals(model, dataCaptor.firstValue["data"]) }
        )
    }

    @Test
    fun `process should render template without data`() {
        val step = StepCode.START

        whenever(freeMarkerConfigurer.configuration).thenReturn(configuration)
        whenever(configuration.getTemplate("start.ftl")).thenReturn(template)

        doAnswer {
            val writer = it.getArgument<StringWriter>(1)
            writer.write("no data text")
            null
        }.whenever(template).process(any(), any())

        val result = messageWriter.process(step)

        val dataCaptor = argumentCaptor<Map<String, Any>>()

        verify(template).process(dataCaptor.capture(), any())

        assertAll(
            { assertEquals("no data text", result) },
            { assertTrue(dataCaptor.firstValue.isEmpty()) }
        )
    }

    @Test
    fun `search menu should render defaults and allow resetting populated filters`() {
        val writer = MessageWriter(FreemarkerConfig().freeMarkerConfigurer().apply { afterPropertiesSet() })
        val menu = SearchTransactionsMessage(writer)
        val defaults = SearchTransactionsDto(period = null, category = null)
        val selected = SearchTransactionsDto(period = "10.11.2026 — 12.11.2026", category = "Доход · Зарплата")

        val defaultText = menu.message(defaults)
        val selectedText = menu.message(selected)
        val defaultRows = menu.inlineButtons(CHAT_ID, defaults).groupBy(MarkupDataDto::rowPos, MarkupDataDto::text)
        val selectedRows = menu.inlineButtons(CHAT_ID, selected).groupBy(MarkupDataDto::rowPos, MarkupDataDto::text)
        val primaryRow = listOf("Период", "Категория", "Найти")
        val resetRow = listOf("Сбросить период", "Сбросить категорию")

        assertAll(
            { assertTrue(defaultText.contains("За всё время")) },
            { assertTrue(defaultText.contains("Все категории")) },
            { assertTrue(selectedText.contains(selected.period!!)) },
            { assertTrue(selectedText.contains(selected.category!!)) },
            { assertEquals(mapOf(0 to primaryRow), defaultRows) },
            { assertEquals(mapOf(0 to primaryRow, 1 to resetRow), selectedRows) }
        )
    }

    @Test
    fun `search templates should prompt for the current date and show an empty result`() {
        val writer = MessageWriter(FreemarkerConfig().freeMarkerConfigurer().apply { afterPropertiesSet() })
        val start = writer.process(StepCode.ENTER_SEARCH_PERIOD, EnterSearchPeriodDto(awaitingEndDate = false))
        val end = writer.process(StepCode.ENTER_SEARCH_PERIOD, EnterSearchPeriodDto(awaitingEndDate = true))
        val emptyResult = ShowTransactionsMessage(writer).message(ShowTransactionsDto(emptyList()))
        val help = writer.process(StepCode.HELP)

        assertAll(
            { assertTrue(start.contains("начальную дату в формате ДД.ММ.ГГГГ или Д.М.ГГГГ")) },
            { assertTrue(end.contains("конечную дату в формате ДД.ММ.ГГГГ или Д.М.ГГГГ")) },
            { assertTrue(emptyResult.contains("Транзакций не найдено")) },
            { assertTrue(help.contains("Обе даты включаются целиком по UTC")) },
            { assertTrue(help.contains("до 10 записей")) }
        )
    }

    @Test
    fun `process should request template by lowercase step name`() {
        val step = StepCode.START

        whenever(freeMarkerConfigurer.configuration).thenReturn(configuration)
        whenever(configuration.getTemplate(any())).thenReturn(template)

        doNothing().whenever(template).process(any(), any())

        messageWriter.process(step)

        verify(configuration).getTemplate("start.ftl")
    }
}