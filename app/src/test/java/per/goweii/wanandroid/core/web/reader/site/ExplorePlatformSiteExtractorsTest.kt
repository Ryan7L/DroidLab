package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.model.FetchedPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.core.config.DailyNewsPlatform

class ExplorePlatformSiteExtractorsTest {

    @Test
    fun githubExtractorExtractsReadmeAndDescriptionAndCleansAnchors() {
        val extractor = GitHubSiteExtractor()
        val url = "https://github.com/google/ksp"
        assertTrue(extractor.matches(url))
        assertFalse(extractor.matches("https://gitlab.com/google/ksp"))

        val html = """
            <html><body>
              <span class="author"><a rel="author">google</a></span>
              <strong itemprop="name"><a>ksp</a></strong>
              <p class="f4 my-3">Kotlin Symbol Processing API</p>
              <relative-time datetime="2026-04-01T10:00:00Z">2026-04-01</relative-time>
              <div id="readme">
                <article class="markdown-body">
                  <div class="markdown-heading"><h1>KSP</h1><a class="anchor" aria-label="Permalink: KSP">#</a></div>
                  <p>Fast lightweight compiler plugin API for Kotlin.</p>
                  <div class="zeroclipboard-container"><button>Copy</button></div>
                  <pre><code>plugins { id("com.google.devtools.ksp") }</code></pre>
                </article>
              </div>
            </body></html>
        """.trimIndent()

        val article = extractor.extract(FetchedPage(url, url, html))
        assertNotNull(article)
        assertEquals("ksp", article!!.title)
        assertEquals("google", article.byline)
        assertTrue(article.contentHtml.contains("Kotlin Symbol Processing API"))
        assertTrue(article.contentHtml.contains("Fast lightweight compiler plugin API"))
        assertFalse(article.contentHtml.contains("zeroclipboard-container"))
        assertFalse(article.contentHtml.contains("Permalink: KSP"))
    }

    @Test
    fun v2exExtractorCombinesTopicSubtleAndReplies() {
        val extractor = V2exSiteExtractor()
        val url = "https://www.v2ex.com/t/1122334"
        assertTrue(extractor.matches(url))
        assertFalse(extractor.matches("https://example.com/t/1"))

        val html = """
            <html><body>
              <div class="header">
                <h1>Kotlin 2.3 新特性体验</h1>
                <small class="gray"><a>dev_user</a> · <span title="2026-04-12 09:30:00 +08:00">2 小时前</span></small>
              </div>
              <div class="topic_content"><p>编译速度提升非常明显。</p></div>
              <div class="subtle">
                <span class="fade">第 1 条附言 · 1 小时前</span>
                <div class="topic_content"><p>补充：K2 模式默认开启。</p></div>
              </div>
              <div class="cell" id="r_1001">
                <strong><a class="dark">reply_a</a></strong>
                <div class="reply_content">已经在生产环境升级成功。</div>
              </div>
            </body></html>
        """.trimIndent()

        val article = extractor.extract(FetchedPage(url, url, html))
        assertNotNull(article)
        assertEquals("Kotlin 2.3 新特性体验", article!!.title)
        assertEquals("dev_user", article.byline)
        assertEquals("2026-04-12 09:30:00", article.publishedAt)
        assertTrue(article.contentHtml.contains("编译速度提升非常明显"))
        assertTrue(article.contentHtml.contains("第 1 条附言"))
        assertTrue(article.contentHtml.contains("K2 模式默认开启"))
        assertTrue(article.contentHtml.contains("精选回复"))
        assertTrue(article.contentHtml.contains("reply_a"))
        assertTrue(article.contentHtml.contains("已经在生产环境升级成功"))
    }

    @Test
    fun helloGitHubExtractorParsesNextDataRepoPayload() {
        val extractor = HelloGitHubSiteExtractor()
        val url = "https://hellogithub.com/repository/abc123"
        assertTrue(extractor.matches(url))

        val html = """
            <html><head></head><body>
              <script id="__NEXT_DATA__" type="application/json">
                {
                  "props": {
                    "pageProps": {
                      "repo": {
                        "full_name": "JetBrains/compose-multiplatform",
                        "summary": "跨平台声明式 UI 框架",
                        "description": "Compose Multiplatform for Android, iOS, Desktop and Web.",
                        "primary_lang": "Kotlin",
                        "stars_str": "17.5k",
                        "license": "Apache-2.0",
                        "url": "https://github.com/JetBrains/compose-multiplatform",
                        "author": "JetBrains",
                        "publish_at": "2026-04-10T08:00:00Z"
                      }
                    }
                  }
                }
              </script>
            </body></html>
        """.trimIndent()

        val article = extractor.extract(FetchedPage(url, url, html))
        assertNotNull(article)
        assertEquals("JetBrains/compose-multiplatform", article!!.title)
        assertEquals("JetBrains", article.byline)
        assertEquals("2026-04-10T08:00:00", article.publishedAt)
        assertTrue(article.contentHtml.contains("跨平台声明式 UI 框架"))
        assertTrue(article.contentHtml.contains("编程语言：Kotlin"))
        assertTrue(article.contentHtml.contains("Stars：17.5k"))
        assertTrue(article.contentHtml.contains("Apache-2.0"))
    }

    @Test
    fun stackOverflowExtractorCombinesQuestionAndAcceptedAnswer() {
        val extractor = StackOverflowSiteExtractor()
        val url = "https://stackoverflow.com/questions/12345/kotlin-flow-statein"
        assertTrue(extractor.matches(url))
        assertTrue(extractor.matches("https://android.stackexchange.com/questions/1"))

        val html = """
            <html><body>
              <h1><a class="question-hyperlink">How does stateIn SharingStarted.WhileSubscribed work?</a></h1>
              <time itemprop="dateCreated" datetime="2026-03-20T12:00:00Z">Mar 20</time>
              <div id="question">
                <div class="js-post-body"><p>Why pass 5000ms stopTimeoutMillis?</p><div class="js-post-menu">Share</div></div>
                <div class="user-details"><a>alice</a></div>
              </div>
              <div id="answers">
                <div class="answer accepted-answer">
                  <div class="js-post-body"><p>To survive configuration changes without restarting upstream.</p></div>
                  <div class="user-details"><a>bob</a></div>
                </div>
              </div>
            </body></html>
        """.trimIndent()

        val article = extractor.extract(FetchedPage(url, url, html))
        assertNotNull(article)
        assertEquals("How does stateIn SharingStarted.WhileSubscribed work?", article!!.title)
        assertEquals("alice", article.byline)
        assertEquals("2026-03-20T12:00:00", article.publishedAt)
        assertTrue(article.contentHtml.contains("5000ms stopTimeoutMillis"))
        assertTrue(article.contentHtml.contains("已采纳回答 · bob"))
        assertTrue(article.contentHtml.contains("survive configuration changes"))
        assertFalse(article.contentHtml.contains("js-post-menu"))
    }

    @Test
    fun wuaipojieExtractorStripsDiscuzJammerNoise() {
        val extractor = WuaipojieSiteExtractor()
        val url = "https://www.52pojie.cn/thread-202020-1-1.html"
        assertTrue(extractor.matches(url))

        val html = """
            <html><body>
              <h1 class="ts"><span id="thread_subject">Android SO 逆向分析笔记</span></h1>
              <div class="authi">
                <a class="xw1">sec_dev</a>
                <em id="authorposton1"><span title="2026-04-11 18:00:00">昨天</span></em>
              </div>
              <div class="pcb">
                <td class="t_f">
                  <i class="pstatus">本帖最后由 sec_dev 于 2026-04-11 编辑</i>
                  <p>使用 Frida Hook JNI_OnLoad 进行动态分析。</p>
                  <font class="jammer">随机反采集干扰字符XYZ</font>
                  <span style="display:none">隐藏垃圾水印</span>
                </td>
              </div>
            </body></html>
        """.trimIndent()

        val article = extractor.extract(FetchedPage(url, url, html))
        assertNotNull(article)
        assertEquals("Android SO 逆向分析笔记", article!!.title)
        assertEquals("sec_dev", article.byline)
        assertTrue(article.contentHtml.contains("Frida Hook JNI_OnLoad"))
        assertFalse(article.contentHtml.contains("随机反采集干扰字符XYZ"))
        assertFalse(article.contentHtml.contains("隐藏垃圾水印"))
        assertFalse(article.contentHtml.contains("本帖最后由"))
    }

    @Test
    fun discourseDevToHuggingFaceSspaiOsChinaFreeBufAiHotAndHackerNewsExtractCleanly() {
        // 1. LINUX DO (Discourse)
        val discourse = DiscourseSiteExtractor()
        val linuxDoUrl = "https://linux.do/t/topic/9988"
        assertTrue(discourse.matches(linuxDoUrl))
        val linuxDoArticle = discourse.extract(
            FetchedPage(
                linuxDoUrl,
                linuxDoUrl,
                """
                <html><body>
                  <h1><a class="fancy-title">自建 Rust API 网关实战</a></h1>
                  <div class="topic-post">
                    <div class="names"><span class="first"><a>neo</a></span></div>
                    <div class="post-date"><time datetime="2026-04-14">2026-04-14</time></div>
                    <div class="cooked"><p>基于 Pingora 实现了低延迟代理。</p><button class="copy-codeblock">Copy</button></div>
                  </div>
                  <div class="topic-post">
                    <div class="names"><span class="first"><a>trinity</a></span></div>
                    <div class="cooked"><p>吞吐量表现很棒！</p></div>
                  </div>
                </body></html>
                """.trimIndent(),
            ),
        )
        assertNotNull(linuxDoArticle)
        assertEquals("自建 Rust API 网关实战", linuxDoArticle!!.title)
        assertTrue(linuxDoArticle.contentHtml.contains("Pingora"))
        assertTrue(linuxDoArticle.contentHtml.contains("精选回复"))
        assertFalse(linuxDoArticle.contentHtml.contains("copy-codeblock"))

        // 2. DEV.to
        val devTo = DevToSiteExtractor()
        val devToUrl = "https://dev.to/android/coroutines-guide"
        assertTrue(devTo.matches(devToUrl))
        val devToArticle = devTo.extract(
            FetchedPage(
                devToUrl,
                devToUrl,
                """
                <html><body>
                  <header class="crayons-article__header"><h1>Structured Concurrency</h1><a class="crayons-link">dev_author</a><time datetime="2026-04-10">2026-04-10</time></header>
                  <div id="article-body"><p>Always scope coroutines cleanly.</p><div class="highlight__panel">Copy</div></div>
                </body></html>
                """.trimIndent(),
            ),
        )
        assertNotNull(devToArticle)
        assertEquals("Structured Concurrency", devToArticle!!.title)
        assertTrue(devToArticle.contentHtml.contains("Always scope coroutines cleanly."))
        assertFalse(devToArticle.contentHtml.contains("highlight__panel"))

        // 3. Hugging Face
        val hf = HuggingFaceSiteExtractor()
        val hfUrl = "https://huggingface.co/papers/2604.00001"
        assertTrue(hf.matches(hfUrl))
        val hfArticle = hf.extract(
            FetchedPage(
                hfUrl,
                hfUrl,
                """
                <html><body>
                  <h1>Efficient Multimodal Transformer</h1>
                  <article class="prose"><p>We propose a compact architecture for on-device inference.</p></article>
                </body></html>
                """.trimIndent(),
            ),
        )
        assertNotNull(hfArticle)
        assertTrue(hfArticle!!.contentHtml.contains("on-device inference"))

        // 4. Sspai
        val sspai = SspaiSiteExtractor()
        val sspaiUrl = "https://sspai.com/post/90001"
        assertTrue(sspai.matches(sspaiUrl))
        val sspaiArticle = sspai.extract(
            FetchedPage(
                sspaiUrl,
                sspaiUrl,
                """
                <html><body>
                  <div class="article-title">终端效率工具推荐 - 少数派</div>
                  <div class="author-info"><span class="nickname">matrix_writer</span></div>
                  <div class="content wangEditor-txt"><p>使用 zoxide 替代 cd 跳转目录。</p><div class="ss-app-card-download">下载App</div></div>
                </body></html>
                """.trimIndent(),
            ),
        )
        assertNotNull(sspaiArticle)
        assertEquals("终端效率工具推荐", sspaiArticle!!.title)
        assertFalse(sspaiArticle.contentHtml.contains("下载App"))

        // 5. OSChina
        val oschina = OsChinaSiteExtractor()
        val oscUrl = "https://www.oschina.net/news/300001"
        assertTrue(oschina.matches(oscUrl))
        val oscArticle = oschina.extract(
            FetchedPage(
                oscUrl,
                oscUrl,
                """
                <html><body>
                  <h1 class="article-box__title">Linux 7.0 正式发布</h1>
                  <div class="article-detail"><div class="content"><p>引入多项调度器优化。</p><div class="ad-wrap">AD</div></div></div>
                </body></html>
                """.trimIndent(),
            ),
        )
        assertNotNull(oscArticle)
        assertTrue(oscArticle!!.contentHtml.contains("调度器优化"))
        assertFalse(oscArticle.contentHtml.contains("ad-wrap"))

        // 6. FreeBuf
        val freeBuf = FreeBufSiteExtractor()
        val fbUrl = "https://www.freebuf.com/articles/web/400001.html"
        assertTrue(freeBuf.matches(fbUrl))
        val fbArticle = freeBuf.extract(
            FetchedPage(
                fbUrl,
                fbUrl,
                """
                <html><body>
                  <span class="title-span">WebView 安全边界剖析</span>
                  <div class="content-detail"><p>校验白名单与 JSBridge 权限。</p><div class="reward-box">打赏</div></div>
                </body></html>
                """.trimIndent(),
            ),
        )
        assertNotNull(fbArticle)
        assertTrue(fbArticle!!.contentHtml.contains("JSBridge 权限"))
        assertFalse(fbArticle.contentHtml.contains("打赏"))

        // 7. AiHot
        val aiHot = AiHotSiteExtractor()
        val aiUrl = "https://aihot.news/item/123"
        assertTrue(aiHot.matches(aiUrl))
        val aiArticle = aiHot.extract(
            FetchedPage(
                aiUrl,
                aiUrl,
                """
                <html><body>
                  <main><h1>新开源代码模型发布</h1><article><p>支持 128K 上下文与工具调用。</p><aside>推荐列表</aside></article></main>
                </body></html>
                """.trimIndent(),
            ),
        )
        assertNotNull(aiArticle)
        assertTrue(aiArticle!!.contentHtml.contains("128K 上下文"))
        assertFalse(aiArticle.contentHtml.contains("推荐列表"))

        // 8. Hacker News
        val hn = HackerNewsSiteExtractor()
        val hnUrl = "https://news.ycombinator.com/item?id=44000001"
        assertTrue(hn.matches(hnUrl))
        val hnArticle = hn.extract(
            FetchedPage(
                hnUrl,
                hnUrl,
                """
                <html><body>
                  <table class="fatitem">
                    <tr><td class="title"><span class="titleline"><a href="https://example.org/sqlite-wal">SQLite WAL internals</a></span></td></tr>
                    <tr><td><a class="hnuser">pg</a> <span class="age" title="2026-04-15T06:00:00 1776232800">3 hours ago</span></td></tr>
                    <tr><td><div class="toptext">Deep dive into write-ahead logging.</div></td></tr>
                  </table>
                  <table class="comment-tree">
                    <tr class="athing comtr">
                      <td><a class="hnuser">commenter1</a><div class="commtext"><p>Checkpoints are key.</p><div class="reply">reply</div></div></td>
                    </tr>
                  </table>
                </body></html>
                """.trimIndent(),
            ),
        )
        assertNotNull(hnArticle)
        assertEquals("SQLite WAL internals", hnArticle!!.title)
        assertEquals("pg", hnArticle.byline)
        assertEquals("2026-04-15T06:00:00", hnArticle.publishedAt)
        assertTrue(hnArticle.contentHtml.contains("https://example.org/sqlite-wal"))
        assertTrue(hnArticle.contentHtml.contains("Deep dive into write-ahead logging."))
        assertTrue(hnArticle.contentHtml.contains("Checkpoints are key."))
        assertFalse(hnArticle.contentHtml.contains("class=\"reply\""))
    }

    @Test
    fun dailyNewsPlatformsAreOnlyTechSourcesAndNormalizePreservesOrder() {
        assertEquals(14, DailyNewsPlatform.entries.size)
        val codes = DailyNewsPlatform.entries.map { it.platformCode }.toSet()
        assertFalse(codes.contains("baidu"))
        assertFalse(codes.contains("weibo"))
        assertFalse(codes.contains("douyin"))

        val parsed = DailyNewsPlatform.parseCodeList("v2ex,baidu,github,v2ex")
        assertEquals(listOf(DailyNewsPlatform.GITHUB, DailyNewsPlatform.V2EX), parsed)
        assertEquals("github,v2ex", DailyNewsPlatform.encodeCodeList(parsed))
        assertEquals(DailyNewsPlatform.entries, DailyNewsPlatform.normalizeSelection(emptyList()))
    }
}
