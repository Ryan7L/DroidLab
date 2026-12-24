package per.goweii.wanandroid.feature.web

import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class PageShareInfoParserTest {
    private fun raw(jsonText: String): String = JsonPrimitive(jsonText).toString()

    @Test
    fun `parses title desc covers from evaluateJavascript string`() {
        val info = PageShareInfoParser.parse(
            raw("""{"title":"标题","desc":"描述","covers":["https://example.com/1.jpg","https://example.com/2.jpg"]}"""),
            url = "https://example.com/a",
            fallbackTitle = "fallback",
        )

        assertEquals("https://example.com/a", info.url)
        assertEquals("标题", info.title)
        assertEquals("描述", info.desc)
        assertEquals(listOf("https://example.com/1.jpg", "https://example.com/2.jpg"), info.covers)
    }

    @Test
    fun `blank title falls back and missing fields are empty`() {
        val info = PageShareInfoParser.parse(
            raw("""{"title":"","desc":"d"}"""),
            url = "u",
            fallbackTitle = "页面标题",
        )

        assertEquals("页面标题", info.title)
        assertEquals("d", info.desc)
        assertEquals(emptyList<String>(), info.covers)
    }

    @Test
    fun `invalid raw falls back without throwing`() {
        val info = PageShareInfoParser.parse("not-json", url = "u", fallbackTitle = "fallback")

        assertEquals(PageShareInfo(url = "u", covers = emptyList(), title = "fallback", desc = ""), info)
    }

    @Test
    fun `blank cover entries are skipped`() {
        val info = PageShareInfoParser.parse(
            raw("""{"title":"t","covers":["", "  ", "https://example.com/a.png"]}"""),
            url = "u",
            fallbackTitle = "fallback",
        )

        assertEquals(listOf("https://example.com/a.png"), info.covers)
    }
}
