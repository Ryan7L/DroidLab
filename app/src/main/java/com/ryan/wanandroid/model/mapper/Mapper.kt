package com.ryan.wanandroid.model.mapper

import android.R.attr.type
import com.ryan.droidlab.model.dto.NaviDto
import com.ryan.wanandroid.model.dto.ArticleDto
import com.ryan.wanandroid.model.dto.ArticleTagDto
import com.ryan.wanandroid.model.dto.BannerDto
import com.ryan.wanandroid.model.dto.BookDto
import com.ryan.wanandroid.model.dto.ChapterDto
import com.ryan.wanandroid.model.dto.CoinInfoDto
import com.ryan.wanandroid.model.dto.CoinRecordDto
import com.ryan.wanandroid.model.dto.OfficialBannerDto
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.dto.PoetryDto
import com.ryan.wanandroid.model.dto.UserInfoDto
import com.ryan.wanandroid.model.dto.UserProfileDto
import com.ryan.wanandroid.model.entity.BannerEntity
import com.ryan.wanandroid.model.entity.BookEntity
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.ArticleTagModel
import com.ryan.wanandroid.model.model.BannerModel
import com.ryan.wanandroid.model.model.BookModel
import com.ryan.wanandroid.model.model.ChapterModel
import com.ryan.wanandroid.model.model.CoinInfoModel
import com.ryan.wanandroid.model.model.CoinRecordModel
import com.ryan.wanandroid.model.model.NaviModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.model.model.PoetryModel
import com.ryan.wanandroid.model.model.UserInfoModel
import com.ryan.wanandroid.model.model.UserProfileModel

fun BookDto.toModel() = BookModel(
    id = id,
    cover = cover,
    author = author,
    name = name,
    desc = desc,
    license = license,
    licenseLink = licenseLink
)

fun BookEntity.toModel() = BookModel(
    id = id,
    cover = cover,
    author = author,
    name = name,
    desc = desc,
    license = license,
    licenseLink = licenseLink
)

fun BookDto.toEntity() = BookEntity(
    id = id,
    cover = cover,
    author = author,
    name = name,
    desc = desc,
    license = license,
    licenseLink = licenseLink
)

fun BannerEntity.toModel(): BannerModel = BannerModel(
    title = title,
    desc = desc,
    id = id,
    imgUrl = imgUrl,
    visible = isVisible,
    order = order,
    route = route,
    url = url,
    footer = footer
)

fun BannerModel.toEntity(source: Int): BannerEntity = BannerEntity(
    title = title,
    desc = desc,
    id = id,
    imgUrl = imgUrl,
    isVisible = visible,
    order = order,
    route = route,
    url = url,
    footer = footer,
    source = source
)

fun BannerDto.toModel(footer: Boolean) = BannerModel(
    title = title,
    desc = null,
    id = null,
    imgUrl = imgUrl,
    visible = null,
    footer = footer,
    order = null,
    route = route,
    url = null,
)

fun OfficialBannerDto.toModel() = BannerModel(
    title = title,
    desc = desc,
    id = id,
    imgUrl = imgUrl,
    visible = visible,
    order = order,
    route = null,
    url = url,
    footer = false
)


fun ArticleTagDto.toModel() = ArticleTagModel(name, url)

//fun List<ArticleTagDto>.toModels() = map { it.toModel() }
fun <T, R> PageDto<T>.toModel(transform: (T) -> R): PageModel<R> {
    return PageModel(
        currPage = currPage,
        data = data.map(transform),
        over = over
    )
}
fun ArticleDto.toModel(isTop: Boolean): ArticleModel {
    val authorName = author.ifBlank {
        shareUser.ifBlank {
            "匿名"
        }
    }
    return ArticleModel(
        top = isTop,
        author = authorName,
        chapterId = chapterId,
        chapterName = chapterName,
        collect = collect,
        desc = desc,
        envelopePic = envelopePic,
        fresh = fresh,
        id = id,
        link = link,
        niceDate = niceDate,
        superChapterId = superChapterId,
        superChapterName = superChapterName,
        title = title,
        userId = userId,
        tag = tags.map { it.toModel() })
}


fun ChapterDto.toModel(): ChapterModel {
    return ChapterModel(
        id = id, name = name, children = children.map { it.toModel() })
}

fun NaviDto.toModel() = NaviModel(
    articles = articles.map { it.toModel(false) }, cid = cid, name = name

)

fun CoinInfoDto.toModel() = CoinInfoModel(
    anim = false,
    coinCount = coinCount,
    rank = rank,
    username = username,
    userId = userId,
    level = level
)

/**
 * DTO → Model 转换
 *
 * 不再接收 password 参数：密码由调用方通过 [BiometricCredentialStore] 单独加密持久化，
 * UserInfoModel 本身不承载任何凭证信息。
 */
fun UserInfoDto.toModel(
) = UserInfoModel(
    email = email,
    username = username,
    id = id,
    sex = type,
    signature = null,
    avatar = icon,
    cover = null,
)

fun UserProfileDto.toModel() = UserProfileModel(
    coinInfo = coinInfo.toModel(),
    userInfo = userInfo.toModel()
)

fun CoinRecordDto.toModel() = CoinRecordModel(count = coinCount, desc = desc)

fun PoetryDto.toModel() = PoetryModel(content)