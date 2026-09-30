package com.ryan.dev.data.mapper

import com.ryan.dev.data.remote.dto.devdto.AdvertDto
import com.ryan.dev.data.remote.dto.devdto.AppVersionDto
import com.ryan.dev.data.remote.dto.devdto.DeveloperInfoDto
import com.ryan.dev.data.remote.dto.devdto.HomePageDto
import com.ryan.dev.data.remote.dto.devdto.ReaderRuleDto
import com.ryan.dev.data.remote.dto.devdto.RecommendDto
import com.ryan.dev.data.remote.dto.trendingdto.TrendingDto
import com.ryan.dev.data.remote.dto.wandto.AuthDto
import com.ryan.dev.data.remote.dto.wandto.BannerDto
import com.ryan.dev.domain.model.AdvertModel
import com.ryan.dev.domain.model.AppVersionModel
import com.ryan.dev.domain.model.AuthModel
import com.ryan.dev.domain.model.BannerModel
import com.ryan.dev.domain.model.DeveloperInfoMode
import com.ryan.dev.domain.model.HomeConfigModel
import com.ryan.dev.domain.model.ReaderRuleModel
import com.ryan.dev.domain.model.TrendingModel
import com.ryan.wanandroid.common.utils.DateRangeEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

fun TrendingDto.toModel() = TrendingModel(
    title = title,
    url = url,
    source = source ?: "",
    content = content,
    publishTime = publishTime ?: dateFormat.format(Date()),
)

fun AppVersionDto.toModel() = AppVersionModel(
    url = downloadUrl,
    urlBackup = backupUrl,
    versionName = versionName,
    versionCode = versionCode,
    lastForceVersionName = lastForcedName,
    lastForceVersionCode = lastForcedCode,
    force = forceUpdate,
    desc = description,
    time = releaseDate
)

fun BannerDto.toModel() = BannerModel(
    imgUrl = imagePath, title = title, route = url
)

fun RecommendDto.toModelList(): List<BannerModel> {
    val list = mutableListOf<BannerModel>()
    banners.forEach {
        list.add(
            BannerModel(
                imgUrl = it.imageUrl, title = it.title, route = it.route, isDeveloperBanner = true
            )
        )
    }
    list.add(
        BannerModel(
            imgUrl = articleFooter.imageUrl,
            title = articleFooter.title,
            route = articleFooter.route,
            isDeveloperBanner = true,
            isFooter = true
        )
    )
    return list
}

fun DeveloperInfoDto.toModel() = DeveloperInfoMode(
    avatar,
    name,
    desc,
    githubUrl,
    jianshuUrl,
    qq,
    qqGroup,
    qqGroupKey,
    qqQrUrl,
    wechatQrUrl,
    alipayQrUrl
)

fun ReaderRuleDto.toModel() = ReaderRuleModel(
    platform, domain, urlRegex
)

fun HomePageDto.toModel() = HomeConfigModel(
    homeTitle,
    toolbarBgColor,
    toolbarBgUrl,
    secondFloorBgUrl,
    secondFloorBgBlur,
    if (enableDateRanges == null) {
        true
    } else {
        if (enableDateRanges.isEmpty()) {
            false
        } else {
            DateRangeEntity.parse(enableDateRanges)?.any { it.containsNow() } ?: false
        }
    })

fun AdvertDto.toModel() = AdvertModel(
    displayMode = displayMode,
    route = route,
    imageUrl = imageUrl,
    duration = duration,
    enable = if (showDateRanges == null) {
        true
    } else {
        if (showDateRanges.isEmpty()) {
            false
        } else {
            DateRangeEntity.parse(showDateRanges)?.any { it.containsNow() } ?: false
        }
    })

fun AuthDto.toModel() = AuthModel(
    email = email,
    username = username,
    id = id,
    sex = 0,
    signature = null,
    avatar = icon,
    cover = null
)
