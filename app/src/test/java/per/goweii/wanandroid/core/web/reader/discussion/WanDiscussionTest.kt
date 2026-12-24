package per.goweii.wanandroid.core.web.reader.discussion

import com.crayon.web.reader.ReaderPipeline
import com.crayon.web.reader.extract.SelectorSiteExtractor
import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.reader.model.ReaderResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.dto.wan.WendaCommentDto
import per.goweii.wanandroid.core.web.reader.site.WanQuestionSiteExtractor

class WanDiscussionTest {
    private val url = "https://www.wanandroid.com/wenda/show/14500?fid=4#msg_id7"

    @Test
    fun onlyRecognizesQuestionDetailUrls() {
        assertEquals(14500, WanQuestionSiteExtractor.questionId(url))
        assertEquals(9, WanQuestionSiteExtractor.questionId("https://wanandroid.com/wenda/show/9/"))
        assertNull(WanQuestionSiteExtractor.questionId("https://wanandroid.com/blog/show/9"))
        assertNull(WanQuestionSiteExtractor.questionId("https://wanandroid.com.example.com/wenda/show/9"))
        assertNull(WanQuestionSiteExtractor.questionId("https://wanandroid.com/wenda/show/9/edit"))
    }

    @Test
    fun questionWinsOverBroadRemoteArticleRule() {
        val generic = object : SiteExtractor by WanQuestionSiteExtractor {
            override val id = "remote:wanandroid"
            override val priority = SelectorSiteExtractor.DEFAULT_PRIORITY
        }
        val page = FetchedPage(url, url, """
            <div id="blogDetail"><h1 class="blog_title">问答标题</h1><div id="show">问题描述</div></div>
        """.trimIndent())
        val result = ReaderPipeline().extract(page, listOf(generic, WanQuestionSiteExtractor)) as ReaderResult.Success
        assertEquals(WanQuestionSiteExtractor.id, result.document.meta.parserId)
    }

    @Test
    fun extractsShortQuestionWithoutCommentsOrEditor() {
        val page = FetchedPage(url, url, """
            <div id="blogDetail"><h1 class="blog_title">每日一问 | Kotlin</h1>
              <p class="blog_note"><span>甲</span><span>2024-06-17 09:16</span></p>
              <div id="show"><div id="wenda_md_container">
                <p>为什么？</p><p><a href="/wenda/show/8857">自助提问入口</a></p>
              </div></div>
            </div>
            <div id="wenda_md_container">编辑器</div><p>网页评论</p>
        """.trimIndent())
        val result = ReaderPipeline().extract(page, listOf(WanQuestionSiteExtractor)) as ReaderResult.Success
        assertEquals(WanQuestionSiteExtractor.id, result.document.meta.parserId)
        assertEquals("甲", result.document.byline)
        assertEquals("为什么？", result.document.plainText)
    }

    @Test
    fun repliesCanReferenceAnonymousAuthorsLaterInTheList() {
        val reply = WendaCommentDto(id = 8, content = "追问", replyCommentId = 7, toUserName = "隐藏姓名")
        val target = WendaCommentDto(id = 7, content = "讨论", anonymous = 1, userName = "隐藏姓名")
        val root = WendaCommentDto(id = 6, content = "回答", replyComments = listOf(reply, target))
        val result = WanDiscussionMapper.map(PageDto(datas = listOf(root)), 14500, url)
        assertEquals("匿名用户", result.answers.single().replies.first().replyTo)
    }

    @Test
    fun keepsApiOrderAndCleansAnswersAndReplies() {
        val reply = WendaCommentDto(id = 3, replyCommentId = 2, toUserName = "私有姓名",
            content = """<img src="/x.jpg" onerror="x()">""")
        val first = WendaCommentDto(id = 2, articleId = 14500, anonymous = 1, userName = "私有姓名",
            content = "<script>bad()</script><p>短回答</p>", replyComments = listOf(reply))
        val next = WendaCommentDto(id = 1, zan = 12, contentMd = "<img src=x>")
        val page = PageDto(datas = listOf(first, next, first.copy(id = 4, articleId = 999)))
        val discussion = WanDiscussionMapper.map(page, 14500, url)
        assertEquals(listOf(2, 1), discussion.answers.map { it.id })
        val answer = discussion.answers.first()
        assertEquals("匿名用户", answer.author)
        assertEquals("匿名用户", answer.replies.single().replyTo)
        assertFalse(answer.contentHtml.contains("bad()"))
        assertFalse(answer.replies.single().contentHtml.contains("onerror"))
        assertTrue(answer.replies.single().contentHtml.contains("https://www.wanandroid.com/x.jpg"))
        assertFalse(discussion.answers.last().contentHtml.contains("<img"))
        assertTrue(discussion.incomplete)
    }
}
