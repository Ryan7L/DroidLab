package per.goweii.wanandroid.core.router

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderRoutePolicyTest {

    @Test
    fun `preferReader routes articles wenda github repos and huggingface models to READER`() {
        val readerUrls = listOf(
            "https://juejin.cn/post/7321000000000000000",
            "https://mp.weixin.qq.com/s?__biz=MzA5&mid=123",
            "https://wanandroid.com/wenda/show/12345",
            "https://github.com/JetBrains/kotlin",
            "https://github.com/JetBrains/kotlin/issues/42",
            "https://huggingface.co/meta-llama/Llama-3-8B",
            "https://v2ex.com/t/1024000",
            "https://stackoverflow.com/questions/12345/kotlin-flow",
            "https://blog.example.com/?p=42",
        )
        for (url in readerUrls) {
            assertEquals("Expected READER for $url", OpenDestination.READER, ReaderRoutePolicy.decide(url, OpenModeIntent.PREFER_READER))
        }
    }

    @Test
    fun `preferReader redirects video tools collaborative docs downloads auth and root homepages to WEB`() {
        val webOnlyUrls = listOf(
            "https://www.bilibili.com/video/BV1xx411c7mD",
            "https://youtu.be/dQw4w9WgXcQ",
            "https://example.feishu.cn/docx/abc123",
            "https://www.yuque.com/team/book/doc",
            "https://codepen.io/pen/abc",
            "https://www.figma.com/file/xyz/design",
            "https://example.com/files/manual.pdf",
            "https://example.com/releases/app.apk",
            "https://example.com/login?next=/home",
            "https://wanandroid.com/tools",
            "https://wanandroid.com/",
            "https://github.com",
            "mailto:dev@example.com",
            "",
        )
        for (url in webOnlyUrls) {
            assertEquals("Expected WEB for $url", OpenDestination.WEB, ReaderRoutePolicy.decide(url, OpenModeIntent.PREFER_READER))
        }
    }

    @Test
    fun `preferWeb and forceWeb always route to WEB even for standard article URLs`() {
        val articleUrl = "https://juejin.cn/post/7321000000000000000"
        assertEquals(OpenDestination.WEB, ReaderRoutePolicy.decide(articleUrl, OpenModeIntent.PREFER_WEB))
        assertEquals(OpenDestination.WEB, ReaderRoutePolicy.decide(articleUrl, OpenModeIntent.FORCE_WEB))
    }
}
