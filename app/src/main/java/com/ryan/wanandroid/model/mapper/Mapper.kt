package com.ryan.wanandroid.model.mapper

import androidx.core.net.toUri
import com.ryan.devdroid.common.utils.ResUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.model.dto.SplashAdDto
import com.ryan.wanandroid.model.dto.AppUpdateDto
import com.ryan.wanandroid.model.dto.ArticleDto
import com.ryan.wanandroid.model.dto.ArticleTagDto
import com.ryan.wanandroid.model.dto.ArticleUrlRuleDto
import com.ryan.wanandroid.model.dto.AuthDto
import com.ryan.wanandroid.model.dto.BookDto
import com.ryan.wanandroid.model.dto.ChapterDto
import com.ryan.wanandroid.model.dto.CoinInfoDto
import com.ryan.wanandroid.model.dto.CoinRecordDto
import com.ryan.wanandroid.model.dto.CollectedArticleDto
import com.ryan.wanandroid.model.dto.CollectedLinkDto
import com.ryan.wanandroid.model.dto.DynamicThemeConfigDto
import com.ryan.wanandroid.model.dto.DailyNewsDto
import com.ryan.wanandroid.model.dto.DeveloperBannerDto
import com.ryan.wanandroid.model.dto.DeveloperInfoDto
import com.ryan.wanandroid.model.dto.MessageDto
import com.ryan.wanandroid.model.dto.ResourceNavDto
import com.ryan.wanandroid.model.dto.OfficialBannerDto
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.dto.ShowMode
import com.ryan.wanandroid.model.dto.TestUserDto
import com.ryan.wanandroid.model.dto.UserProfileDto
import com.ryan.wanandroid.model.model.SplashAdModel
import com.ryan.wanandroid.model.model.AppUpdateModel
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.ArticleTagModel
import com.ryan.wanandroid.model.model.ArticleUrlRuleModel
import com.ryan.wanandroid.model.model.AuthModel
import com.ryan.wanandroid.model.model.BannerModel
import com.ryan.wanandroid.model.model.BookModel
import com.ryan.wanandroid.model.model.ChapterModel
import com.ryan.wanandroid.model.model.CoinInfoModel
import com.ryan.wanandroid.model.model.CoinRecordModel
import com.ryan.wanandroid.model.model.CollectedLinkModel
import com.ryan.wanandroid.model.model.DynamicThemeConfigModel
import com.ryan.wanandroid.model.model.DailyNewsModel
import com.ryan.wanandroid.model.model.DeveloperInfoModel
import com.ryan.wanandroid.model.model.MessageModel
import com.ryan.wanandroid.model.model.ResourceNavModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.model.model.TestUserModel
import com.ryan.wanandroid.model.model.UserProfileModel
import com.ryan.wanandroid.utils.DateRangeParser
import com.ryan.wanandroid.utils.containsNow
import java.text.SimpleDateFormat
import java.util.Date


fun <T, R> PageDto<T>.toModel(mapper: (T) -> R): PageModel<R> {
    return PageModel(
        curPage = curPage, data = datas.map { mapper(it) }, over = over
    )
}

fun DeveloperInfoDto.toModel() = DeveloperInfoModel(
    avatar = icon,
    developerName = name,
    sign = desc,
    github = github,
    jianshu = jianshu,
    qq = qq,
    qqGroup = qq_group,
    qqGroupKey = qq_group_key,
    qqQrCode = qq_qrcode,
    wxQrCode = wx_qrcode,
    zfbQrCode = zfb_qrcode
)

fun SplashAdDto.toModel(shouldShowNow: Boolean?) = SplashAdModel(
    showMode = ShowMode.from(showMode), shouldShowNow = shouldShowNow ?: if (image.isBlank()) false else {
        DateRangeParser.parse(showAtDate)?.containsNow() ?: false
    }, duration = duration.toLong(), img = image, route = route
)

fun DynamicThemeConfigDto.toModel(enableNow: Boolean?) = DynamicThemeConfigModel(
    gray = grayFilter,
    theme = theme,
    homeTitle = homeTitle,
    actionBarBgColor = actionBarBgColor,
    actionBarBgImageUrl = actionBarBgImageUrl,
    secondFloorBgImageUrl = secondFloorBgImageUrl,
    secondFloorBgImageBlurPercent = secondFloorBgImageBlurPercent,
    enableNow = enableNow ?: (DateRangeParser.parse(enableAtDate)?.containsNow() ?: true)
)

fun AppUpdateDto.toModel() = AppUpdateModel(
    url = url,
    urlBackup = url_backup,
    versionName = version_name,
    versionCode = version_code,
    minForceVersionName = last_force_version_name,
    minForceVersionCode = last_force_version_code,
    isForceUpdate = force,
    description = desc,
    publishTime = time
)

fun ArticleUrlRuleDto.toModel() = ArticleUrlRuleModel(
    name = name, host = host, regex = regex
)

fun OfficialBannerDto.toModel() = BannerModel(
    imgUrl = imagePath, title = title, route = url, isOfficial = true
)

fun DeveloperBannerDto.BannerDto.toModel(isFooter: Boolean = false) = BannerModel(
    imgUrl = url, title = title, route = route, isFooter = isFooter
)

fun DeveloperBannerDto.toModels(): List<BannerModel> {
    val list = mutableListOf<BannerModel>()
    list.addAll(bannerList.map { it.toModel() })
    list.add(articleFooter.toModel(true))
    return list
}
fun ArticleTagDto.toModel() = ArticleTagModel(
    name = name,
    url = url
)
fun ArticleDto.toModel(isTop: Boolean = false,originId: Int = 0) = ArticleModel(
    author = author.ifBlank {
        shareUser.ifBlank {
            ResUtils.getString(
                R.string.anonymous
            )
        }
    },
    chapterId = chapterId,
    chapterName = chapterName,
    collect = collect,
    desc = desc,
    envelopePic = envelopePic,
    top = isTop,
    fresh = fresh,
    id = id,
    link = link,
    niceDate = niceDate,
    superChapterName = superChapterName,
    superChapterId = superChapterId,
    title = title,
    userId = userId,
    tags = tags.map { it.toModel() },
    originId = originId
)

fun AuthDto.toModel() = AuthModel(
    email = email,
    id = id,
    username = username
)
fun CollectedArticleDto.toModel() = ArticleModel(
    author = author,
    chapterId = chapterId,
    chapterName = chapterName,
    collect = true,
    desc = desc,
    envelopePic = envelopePic,
    top = false,
    fresh = false,
    id = id,
    link = link,
    niceDate = niceDate,
    superChapterName = "",
    superChapterId = 0,
    title = title,
    userId = userId,
    tags = emptyList(),
    originId = originId
)

fun ChapterDto.toModel(): ChapterModel {
    return ChapterModel(
        id = id, name = name, children = children.map { it.toModel() })
}

fun ChapterDto.toBookModel(): BookModel = BookModel(
    author = author,
    cover = cover,
    desc = desc,
    id = id,
    license = lisense,
    licenseLink = lisenseLink,
    name = name
)
fun CollectedLinkDto.toModel() = CollectedLinkModel(
    id = id,
    link = link,
    name = name
)

fun ResourceNavDto.toModel() = ResourceNavModel(
    articles = articles.map { it.toModel() },
    name = name
)
fun CoinInfoDto.toModel() = CoinInfoModel(
    coinCount = coinCount,
    nickname = nickname,
    rank = rank,
    userId = userId,
    username = username,
    level = level
)

fun UserProfileDto.toModel() = UserProfileModel(
    coinInfo = coinInfo.toModel(),
    shareArticles = shareArticles.toModel { it.toModel() }
)
//
fun CoinRecordDto.toModel() = CoinRecordModel(
    coinCount = coinCount,
    desc = desc,
)

fun BookDto.toModel() = BookModel(
    author = author,
    cover = cover,
    desc = desc,
    id = id,
    license = license,
    licenseLink = licenseLink,
    name = name,
)

fun MessageDto.toModel() = MessageModel(
    realLink = fullLink.toUri()
        .buildUpon()
        .appendQueryParameter("fid", fromUserId.toString())
        .appendQueryParameter("date", SimpleDateFormat("yyyy_MM_dd_HH_mm_ss").format(Date(date)))
        .appendQueryParameter("message", message)
        .appendQueryParameter("scrollToKeywords", message
            .substring(0, message.length.coerceAtMost(20))
            .split(Regex("[ ]"))
            .joinToString(","))
        .build()
        .toString(),
    date = date,
    fromUser = fromUser,
    id = id,
    message = message,
    niceDate = niceDate,
    tag = tag,
    title = title
)

fun DailyNewsDto.toModel() = DailyNewsModel(
    title = title,
    url = url,
    publishTime = publish_time
)

fun TestUserDto.toModel() = TestUserModel(
    userId =  userId,
    userName = userName
)