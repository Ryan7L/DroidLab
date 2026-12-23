package per.goweii.refactory.data.mapper

import androidx.core.text.HtmlCompat
import per.goweii.refactory.data.remote.dto.developer.ReaderRuleDto
import per.goweii.refactory.data.remote.dto.developer.RecommendBannerDto
import per.goweii.refactory.data.remote.dto.developer.RecommendDto
import per.goweii.refactory.data.remote.dto.trending.TrendingDto
import per.goweii.refactory.data.remote.dto.wan.ArticleDto
import per.goweii.refactory.data.remote.dto.wan.BannerDto
import per.goweii.refactory.data.remote.dto.wan.ChapterDto
import per.goweii.refactory.data.remote.dto.wan.CoinInfoDto
import per.goweii.refactory.data.remote.dto.wan.HotKeyDto
import per.goweii.refactory.data.remote.dto.wan.NaviDto
import per.goweii.refactory.data.remote.dto.wan.PageDto
import per.goweii.refactory.data.remote.dto.wan.ShareArticlesDto
import per.goweii.refactory.data.remote.dto.wan.TagDto
import per.goweii.refactory.domain.model.developer.ReaderRuleModel
import per.goweii.refactory.domain.model.trending.DailyNewsModel
import per.goweii.refactory.domain.model.wan.ArticleModel
import per.goweii.refactory.domain.model.wan.BannerModel
import per.goweii.refactory.domain.model.wan.ChapterModel
import per.goweii.refactory.domain.model.wan.HotKeyModel
import per.goweii.refactory.domain.model.wan.NaviModel
import per.goweii.refactory.domain.model.wan.PageModel
import per.goweii.refactory.domain.model.wan.TagModel
import per.goweii.refactory.domain.model.wan.UserCoinModel
import per.goweii.refactory.domain.model.wan.UserPageModel

/**
 * WanAndroid DTO → Domain Model 映射工具。
 */

/** 将 WanAndroid 官方 Banner DTO 转换为领域模型（自动解码标题中的 HTML 实体）。 */
fun BannerDto.toDomain(): BannerModel = BannerModel(
    imgUrl = imagePath.trim(),
    title = decodeHtmlText(title),
    route = url.trim(),
    isDeveloperBanner = false,
    isFooter = false,
)

/**
 * 将开发者推荐 Banner DTO 转换为领域模型。
 *
 * @param isDeveloperBanner 是否来自开发者静态推荐配置
 * @param isFooter 是否作为文章底部推广位展示
 */
fun RecommendBannerDto.toDomain(
    isDeveloperBanner: Boolean = true,
    isFooter: Boolean = false,
): BannerModel = BannerModel(
    imgUrl = imageUrl.trim(),
    title = decodeHtmlText(title),
    route = route.trim(),
    isDeveloperBanner = isDeveloperBanner,
    isFooter = isFooter,
)

/**
 * 将开发者推荐配置转换为可展示的 Banner 列表：过滤空图片项，
 * 当 [includeFooter] 为 `true` 且 [RecommendDto.articleFooter] 有有效图片时追加在末尾。
 */
fun RecommendDto.toBannerModels(includeFooter: Boolean = false): List<BannerModel> = buildList {
    banners
        .filter { it.imageUrl.isNotBlank() }
        .forEach { add(it.toDomain(isDeveloperBanner = true, isFooter = false)) }
    if (includeFooter && articleFooter.imageUrl.isNotBlank()) {
        add(articleFooter.toDomain(isDeveloperBanner = true, isFooter = true))
    }
}

/** 将阅读器站点规则 DTO 转换为领域模型。 */
fun ReaderRuleDto.toDomain(): ReaderRuleModel = ReaderRuleModel(
    platform = platform.trim(),
    domain = domain.trim(),
    regex = urlRegex.trim(),
)

/** 将文章标签 DTO 转换为领域模型。 */
fun TagDto.toDomain(): TagModel = TagModel(
    name = name.trim(),
    url = url,
)

/** 递归将章节/分类树 DTO 转换为领域模型，并清洗文本字段中的 HTML 实体。 */
fun ChapterDto.toDomain(): ChapterModel = ChapterModel(
    author = decodeHtmlText(author),
    children = children.map { it.toDomain() },
    courseId = courseId,
    cover = cover.trim(),
    desc = decodeHtmlText(desc),
    id = id,
    lisense = lisense.trim(),
    lisenseLink = lisenseLink.trim(),
    name = decodeHtmlText(name),
    order = order,
    parentChapterId = parentChapterId,
    type = type,
    userControlSetTop = userControlSetTop,
    visible = visible,
)

/**
 * 将文章 DTO 转换为领域模型。
 *
 * 边界回退规则：
 * - 作者优先取 [ArticleDto.author]，为空时回退 [ArticleDto.shareUser]（见 [ArticleDto.displayAuthor]）；
 * - 展示日期优先取非空 [ArticleDto.niceDate]，否则回退 [ArticleDto.niceShareDate]；
 * - [ArticleModel.shareDate] 在 `shareDate == null`（如 `navi/json`）时回退 [ArticleDto.publishTime]（毫秒）。
 */
fun ArticleDto.toDomain(isTop: Boolean = false): ArticleModel = ArticleModel(
    author = displayAuthor,
    chapterId = chapterId,
    chapterName = decodeHtmlText(chapterName.orEmpty()),
    isCollect = collect,
    courseId = courseId,
    desc = decodeHtmlText(desc.orEmpty()),
    coverImg = envelopePic.orEmpty().trim(),
    isFresh = fresh,
    id = id,
    url = link,
    publishDate = niceDate?.takeIf { it.isNotBlank() } ?: niceShareDate.orEmpty(),
    origin = origin.orEmpty(),
    realSuperChapterId = realSuperChapterId,
    shareDate = shareDate ?: publishTime,
    superChapterId = superChapterId,
    superChapterName = decodeHtmlText(superChapterName.orEmpty()),
    tags = tags.map { it.toDomain() },
    title = decodeHtmlText(title),
    type = type,
    userId = userId,
    isTop = isTop,
)

/** 将导航分组 DTO 转换为领域模型（自动解码分组名与导航项标题的 HTML 实体）。 */
fun NaviDto.toDomain(): NaviModel = NaviModel(
    cid = cid,
    name = decodeHtmlText(name),
    articles = articles.map { it.toDomain(isTop = false) },
)

/** 将每日热榜 DTO 转换为领域模型（自动解码标题中的 HTML 实体）。 */
fun TrendingDto.toDomain(): DailyNewsModel = DailyNewsModel(
    title = decodeHtmlText(title),
    url = url.trim(),
    content = content.orEmpty().trim(),
    source = source.orEmpty().trim(),
    publishTime = publishTime.orEmpty().trim(),
)

/** 将搜索热词 DTO 转换为领域模型。 */
fun HotKeyDto.toDomain(): HotKeyModel = HotKeyModel(
    id = id,
    name = decodeHtmlText(name),
    link = link.trim(),
)

/** 将用户积分概要 DTO 转换为领域模型。 */
fun CoinInfoDto.toDomain(): UserCoinModel = UserCoinModel(
    userId = userId,
    username = username.ifBlank { nickname }.trim(),
    coinCount = coinCount,
    rank = rank.trim(),
    level = level,
)

/** 将用户分享主页 DTO 转换为领域模型。 */
fun ShareArticlesDto.toDomain(): UserPageModel = UserPageModel(
    coinInfo = coinInfo.toDomain(),
    shareArticles = shareArticles.toDomain { it.toDomain(isTop = false) },
)

/** 将通用分页响应 [PageDto] 转换为领域分页模型 [PageModel]。 */
fun <T, R> PageDto<T>.toDomain(mapper: (T) -> R): PageModel<R> = PageModel(
    curPage = curPage,
    data = datas.map(mapper),
    offset = offset,
    over = over,
    pageCount = pageCount,
    size = size,
    total = total,
)

/**
 * 清洗 WanAndroid 接口标题/摘要中的 HTML 实体与标签（如 `&mdash;`、`&ldquo;`、`<em>`）。
 */
internal fun decodeHtmlText(rawHtml: String): String {
    if (rawHtml.isBlank()) return ""
    // 不含 HTML 实体或标签时走快速路径，避免不必要的 HtmlCompat 解析开销
    if (!rawHtml.contains('&') && !rawHtml.contains('<')) return rawHtml.trim()
    return HtmlCompat.fromHtml(rawHtml, HtmlCompat.FROM_HTML_MODE_LEGACY)
        .toString()
        // 将 &nbsp; 解码产生的不间断空格替换为普通空格，避免排版异常
        .replace('\u00A0', ' ')
        .trim()
}
