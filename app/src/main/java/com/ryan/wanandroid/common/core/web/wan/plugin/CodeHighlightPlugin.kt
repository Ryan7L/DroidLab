package com.ryan.wanandroid.common.core.web.wan.plugin

import android.util.Log
import android.webkit.WebView
import com.ryan.wanandroid.common.core.web.core.RequestScope
import com.ryan.wanandroid.common.core.web.core.cache.Cache
import com.ryan.wanandroid.common.core.web.core.inject.EvaluateJavascriptExecutor
import com.ryan.wanandroid.common.core.web.core.inject.InjectionStage
import com.ryan.wanandroid.common.core.web.core.inject.JsExecutor
import com.ryan.wanandroid.common.core.web.core.inject.JsInjectionPlanner
import com.ryan.wanandroid.common.core.web.core.inject.JsInjectionRule
import com.ryan.wanandroid.common.core.web.core.inject.JsPayload
import com.ryan.wanandroid.common.core.web.core.inject.JsRuleMatcher
import com.ryan.wanandroid.common.core.web.core.inject.JsRuleRepository
import com.ryan.wanandroid.common.core.web.core.inject.JsScriptResolver
import com.ryan.wanandroid.common.core.web.core.inject.TextFetcher
import com.ryan.wanandroid.common.core.web.core.model.FrameScope
import com.ryan.wanandroid.common.core.web.core.model.WebRequestContext
import com.ryan.wanandroid.common.core.web.core.model.WebResponse
import com.ryan.wanandroid.common.core.web.core.plugin.WebViewPlugin

/**
 * 代码高亮插件
 *
 * 使用 core 层的 JS 注入基础设施（JsInjectionPlanner），
 * 在页面加载完成后注入 highlight.js，为代码块添加语法高亮。
 *
 * 与 JsInjectionPlugin 的区别：
 * - JsInjectionPlugin 使用服务端下发的规则（JsRuleRepository 从后端拉取）
 * - CodeHighlightPlugin 使用本地硬编码规则，自包含，不依赖服务端
 *
 * 职责：
 * 1. 不拦截资源请求（match 返回 false）
 * 2. 通过 JsInjectionPlanner 在 PAGE_FINISHED 阶段注入高亮脚本
 */
class CodeHighlightPlugin(
    private val executor: JsExecutor = EvaluateJavascriptExecutor,
) : WebViewPlugin {
    override val name = "CodeHighlight"
    override val priority = 70
    override var enabled = true

    /** 本地硬编码的高亮规则仓库 */
    private val repository = CodeHighlightRuleRepository()

    /** 使用 core 层的 Planner 组合 Repository + Matcher + Resolver */
    private val planner = JsInjectionPlanner(
        repository = repository,
        matcher = JsRuleMatcher(),
        resolver = JsScriptResolver(
            remoteScriptCache = NoOpCache(),
            remoteFetcher = TextFetcher { _, _ -> null },
        ),
    )

    override fun match(requestContext: WebRequestContext): Boolean = false

    override fun intercept(requestContext: WebRequestContext, scope: RequestScope): WebResponse? = null

    override fun onPageStarted(webView: WebView, url: String) {
        Log.d(TAG, "onPageStarted: url=$url (skip, not our stage)")
    }

    override fun onPageFinished(webView: WebView, url: String) {
        val ctx = buildPageContext(url)
        val rules = repository.getRules()
        Log.d(TAG, "onPageFinished: url=$url")
        Log.d(TAG, "  ├─ repository rules: ${rules.size}")
        rules.forEach { rule ->
            Log.d(TAG, "  │  └─ rule[id=${rule.id}, enabled=${rule.enabled}, stage=${rule.stage}, urlRegex=${rule.urlRegex}]")
        }
        val scripts = planner.plan(ctx, RequestScope(), InjectionStage.PAGE_FINISHED)
        Log.d(TAG, "  ├─ planner.plan() → ${scripts.size} script(s)")
        if (scripts.isEmpty()) {
            Log.w(TAG, "  └─ no scripts to inject! Check rule matching (stage/urlRegex/frameScope)")
        } else {
            scripts.forEachIndexed { i, script ->
                Log.d(TAG, "  ├─ executing script[$i] (${script.length} chars)")
                executor.execute(webView, script)
            }
            Log.d(TAG, "  └─ all scripts injected successfully")
        }
    }

    private fun buildPageContext(url: String) = WebRequestContext(
        pageUrl = url,
        url = url,
        method = "GET",
        requestHeaders = null,
        userAgent = null,
        isMainFrame = true,
    )

    companion object {
        private const val TAG = "CodeHighlightPlugin"
    }
}

/**
 * 代码高亮规则仓库：提供硬编码的 highlight.js 注入规则。
 *
 * 不依赖服务端，规则直接内嵌在客户端。
 * 匹配所有 HTTP/HTTPS 页面，在 PAGE_FINISHED 阶段注入。
 */
private class CodeHighlightRuleRepository : JsRuleRepository {
    private val rules = listOf(
        JsInjectionRule(
            id = "code_highlight",
            enabled = true,
            priority = 0,
            urlRegex = "https?://.*",
            frameScope = FrameScope.MAIN_FRAME_ONLY,
            stage = InjectionStage.PAGE_FINISHED,
            payload = JsPayload.Inline(HIGHLIGHT_SCRIPT),
        )
    )

    override fun getRules(): List<JsInjectionRule> = rules

    override fun refresh() { /* 硬编码规则，无需刷新 */ }

    companion object {
        private const val HIGHLIGHT_SCRIPT = """
            (function() {
                var codeBlocks = document.querySelectorAll('pre code');
                console.log('[CodeHighlight] found ' + codeBlocks.length + ' code blocks');
                if (codeBlocks.length === 0) return;
                if (document.getElementById('highlight-js-css')) {
                    console.log('[CodeHighlight] already injected, skip');
                    return;
                }

                var link = document.createElement('link');
                link.id = 'highlight-js-css';
                link.rel = 'stylesheet';
                link.href = 'https://cdnjs.cloudflare.com/ajax/libs/highlight.js/11.9.0/styles/github-dark.min.css';
                document.head.appendChild(link);

                var script = document.createElement('script');
                script.src = 'https://cdnjs.cloudflare.com/ajax/libs/highlight.js/11.9.0/highlight.min.js';
                script.onload = function() {
                    hljs.highlightAll();
                    console.log('[CodeHighlight] highlight.js loaded, highlighted ' + document.querySelectorAll('.hljs').length + ' blocks');
                };
                script.onerror = function() { console.log('[CodeHighlight] failed to load highlight.js from CDN'); };
                document.head.appendChild(script);

                var style = document.createElement('style');
                style.id = 'highlight-js-custom-style';
                style.textContent = 'pre{border-radius:8px!important;margin:16px 0!important;overflow-x:auto!important}pre code{font-family:"JetBrains Mono","Fira Code","Source Code Pro",Menlo,Monaco,Consolas,monospace!important;font-size:14px!important;line-height:1.6!important;padding:16px!important;display:block!important;overflow-x:auto!important}';
                document.head.appendChild(style);
            })();
        """
    }
}

/** 空操作缓存：CodeHighlightPlugin 只使用 Inline 脚本，不需要远端脚本缓存 */
private class NoOpCache : Cache<String, String> {
    override fun get(key: String): String? = null
    override fun put(key: String, value: String) {}
}
