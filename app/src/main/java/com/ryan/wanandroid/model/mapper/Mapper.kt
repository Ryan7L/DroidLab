package com.ryan.wanandroid.model.mapper

import com.ryan.wanandroid.model.dto.AdDto
import com.ryan.wanandroid.model.dto.ConfigDto
import com.ryan.wanandroid.model.dto.DeveloperInfoDto
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.dto.ShowMode
import com.ryan.wanandroid.model.model.AdModel
import com.ryan.wanandroid.model.model.ConfigModel
import com.ryan.wanandroid.model.model.DeveloperInfoModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.utils.DateRangeParser
import com.ryan.wanandroid.utils.containsNow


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

fun AdDto.toModel() = AdModel(
    showMode = ShowMode.from(showMode), shouldShowNow = if (image.isBlank()) false else {
        DateRangeParser.parse(showAtDate)?.containsNow() ?: false
    }, duration = duration.toLong(), img = image, route = route
)

fun ConfigDto.toModel() = ConfigModel(
    gray = grayFilter,
    theme = theme,
    homeTitle = homeTitle,
    actionBarBgColor = actionBarBgColor,
    actionBarBgImageUrl = actionBarBgImageUrl,
    secondFloorBgImageUrl = secondFloorBgImageUrl,
    secondFloorBgImageBlurPercent = secondFloorBgImageBlurPercent,
    enableNow = DateRangeParser.parse(enableAtDate)?.containsNow() ?: true
)

