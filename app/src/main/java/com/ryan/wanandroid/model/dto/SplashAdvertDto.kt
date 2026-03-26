package com.ryan.wanandroid.model.dto

import android.text.TextUtils
import com.ryan.wanandroid.utils.DateRangeUtils
import kotlinx.serialization.Serializable
import java.util.Locale

/**
 *      {
 *           "_showMode_": "不显示:do_not_show或空;每天一次:once_of_day;每次启动:every_time",
 *           "showMode": "every_time",
 *           "_showAtDate_": "null为不区分时间段，[]为不显示，指定日期范围[202012250000-202101040000]及按指定的显示",
 *           "showAtDate": [
 *             "202601290000-202603032359"
 *           ],
 *           "_duration_": "显示时长，单位毫秒，小于等于0不会自动消失",
 *           "duration": 10000,
 *           "route": "wana://www.wanandroid.com/mine/about_me",
 *           "image": "https://gitee.com/goweii/WanAndroidServer/raw/master/advert/buy_me_a_coffee.jpg"
 *       }
 *
 */
@Serializable
data class SplashAdvertDto(
    val showMode: String,
    val showAtDate: List<String>?,
    val duration: Long,
    val route: String,
    val image: String
) {
    fun enableNow(): Boolean = DateRangeUtils.parse(showAtDate)?.any {
        DateRangeUtils.containsNow(it)
    } ?: true
}

enum class ShowMode {
    DO_NOT_SHOW, ONCE_OF_DAY, EVERY_TIME, ;

    companion object {
        @JvmStatic
        fun from(value: String): ShowMode {
            for (showMode in entries) {
                if (TextUtils.equals(
                        value.lowercase(Locale.getDefault()), showMode.name.lowercase(
                            Locale.getDefault()
                        )
                    )
                ) {
                    return showMode
                }
            }
            return DO_NOT_SHOW
        }
    }
}