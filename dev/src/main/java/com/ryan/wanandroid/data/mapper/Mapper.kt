package com.ryan.wanandroid.data.mapper

import com.ryan.wanandroid.common.utils.DateRangeEntity
import com.ryan.wanandroid.data.local.entity.BookmarkEntity
import com.ryan.wanandroid.data.local.entity.ReadingRecordEntity
import com.ryan.wanandroid.data.remote.dto.AppVersionDto
import com.ryan.wanandroid.data.remote.dto.AuthDto
import com.ryan.wanandroid.data.remote.dto.DeveloperBannerDto
import com.ryan.wanandroid.data.remote.dto.PoetryDataDto
import com.ryan.wanandroid.data.remote.dto.ThemeConfigDto
import com.ryan.wanandroid.data.remote.dto.TrendingDto
import com.ryan.wanandroid.data.remote.dto.WanBannerDto
import com.ryan.wanandroid.data.remote.response.PoetryResponse
import com.ryan.wanandroid.data.remote.response.TrendingResponse
import com.ryan.wanandroid.data.remote.response.WanResponse
import com.ryan.wanandroid.domain.model.AppVersionModel
import com.ryan.wanandroid.domain.model.AuthModel
import com.ryan.wanandroid.domain.model.BannerModel
import com.ryan.wanandroid.domain.model.BookmarkModel
import com.ryan.wanandroid.domain.model.ReadingRecordModel
import com.ryan.wanandroid.domain.model.ThemeConfigModel
import com.ryan.wanandroid.domain.model.TrendingModel

fun AppVersionDto.toModel() = AppVersionModel(
    url = url,
    urlBackup = urlBackup,
    versionName = versionName,
    versionCode = versionCode,
    lastForceVersionName = lastForceVersionName,
    lastForceVersionCode = lastForceVersionCode,
    force = force,
    desc = desc,
    time = time
)

/**
 * ThemeDto.theme 是服务端下发的字符串（"red"/"green"/"gold"/"pink"/""等），
 * ThemeModel.theme 已改为 Int（对应 ThemeSkin.code）。
 * 在此处做转换，保持 ThemeManager / GrayFilterManager 不依赖字符串。
 */
private fun themeNameToCode(name: String?): Int = when (name?.trim()?.lowercase()) {
    "red" -> 1
    "green" -> 2
    "gold" -> 3
    "pink" -> 4
    else -> 0  // "default" / "" / null / 未知值 → 默认皮肤
}

fun ThemeConfigDto.toModel(testTheme: String? = null, enable: Boolean? = null) =
    ThemeConfigModel(
        grayEnable = grayEnable,
        theme = themeNameToCode(testTheme ?: theme),
        homePageTitle = homePageTitle ?: "首页",
        actionBarBgColor = actionBarBgColor,
        actionBarBgImageUrl = actionBarBgImageUrl,
        secondFloorBgImageUrl = secondFloorBgImageUrl,
        secondFloorBgImageBlurPercent = secondFloorBgImageBlurPercent,
        enableAtNow = enable ?: if (enableAtDate == null) {
            true
        } else {
            if (enableAtDate.isEmpty()) {
                false
            } else {
                DateRangeEntity.parse(enableAtDate)?.any { it.containsNow() } ?: false
            }
        }
    )

/**
 * 将第三方"今日热点"接口的响应格式,转换成项目统一的 [WanResponse] 格式,
 * 以便复用 [com.ryan.wanandroid.data.repository.BaseRepository] 里
 * execute {} / executeNullable {} 统一的业务码判断和异常收敛逻辑,
 * 不需要单独为这个第三方接口再写一套判断分支。
 *
 * 字段映射关系:
 * - TrendingResponse.data (List<T>)  → WanResponse.data (作为整体,即 List<T> 本身当作"业务数据")
 * - TrendingResponse.status ("200") → WanResponse.code  (转换成项目约定的 0=成功 语义,不是直接透传原始状态码)
 * - TrendingResponse.msg            → WanResponse.message
 */
fun <T> TrendingResponse<T>.toWanResponse(): WanResponse<List<T>> {
    // 第三方接口用字符串 "200" 表示成功,但项目内部约定 code == 0 才是成功
    // (对应 BaseRepository.CODE_SUCCESS),两套业务码规则不一致,
    // 这里做一次显式转换,避免这个协议差异泄漏到 Repository/ViewModel 层
    val isSuccess = status == "200"
    
    return WanResponse(
        data = data, code = if (isSuccess) {
            0
        } else {
            // 失败时保留原始状态码转成 Int 传下去,方便排查是第三方接口返回了什么错误码;
            // 用 toIntOrNull() 而不是 toInt(),防止 status 出现非数字内容(比如 "error")时直接崩溃
            status.toIntOrNull() ?: -1
        }, message = msg
    )
}


/**
 * 将新诗词接口的原始响应，转换成项目统一的 [WanResponse] 格式。
 *
 * 这里 code == 200 表示成功，跟项目内部约定的 code == 0 才是成功不一致，
 * 同样需要做一次显式转换，避免这个接口特有的业务码规则泄漏到 Repository 层。
 */
fun PoetryResponse.toWanResponse(): WanResponse<PoetryDataDto> {
    val isSuccess = code == 200
    
    return WanResponse(
        data = data, code = if (isSuccess) 0 else code, message = message
    )
}

fun TrendingDto.toModel() = TrendingModel(
    title = title, url = url, source = source, content = content, publishTime = publishTime
)


fun BookmarkEntity.toModel() = BookmarkModel(
    url = url, title = title, time = time
)

fun ReadingRecordEntity.toModel() = ReadingRecordModel(
    url = url,
    title = title,
    time = time,
    lastTime = lastTime,
    percent = (percent.toFloat() / ReadingRecordEntity.PERCENT_SCALE).coerceIn(0f, 1f)
)

/** 供 Repository 把 0f~1f 的比例换算成落库用的整数刻度 */
internal fun Float.toStoredPercent(): Int =
    (coerceIn(0f, 1f) * ReadingRecordEntity.PERCENT_SCALE).toInt()

fun AuthDto.toModel() = AuthModel(
    email = email, username = username, password = password, avatar = icon, id = id
)

fun WanBannerDto.toModel() = BannerModel(
    imgUrl = imagePath, title = title, route = url
)

fun DeveloperBannerDto.toModelList(): List<BannerModel> {
    val list = mutableListOf<BannerModel>()
    bannerList.forEach {
        list.add(BannerModel(imgUrl = it.url, title = it.title, route = it.route, isDeveloperBanner = true))
    }
    list.add(BannerModel(imgUrl = articleFooter.url, title = articleFooter.title, route = articleFooter.route, isDeveloperBanner = true, isFooter = true))
    return list
}