package per.goweii.wanandroid.domain.passcode

import android.content.Context
import androidx.annotation.StringRes
import per.goweii.wanandroid.R

/**
 * 口令弹窗展示元信息（只携带资源 ID 与可选格式化参数，兼容 6 语言动态切换）。
 */
data class PasscodePresentation(
    @param:StringRes val messageRes: Int,
    @param:StringRes val actionLabelRes: Int,
    /** 当 [messageRes] 含 `%s` 占位符时传入的格式化参数；无占位符时为 `null`。 */
    val messageArg: String? = null,
) {
    /** 结合可选的 [messageArg] 解析最终提示文案。 */
    fun resolveMessage(context: Context): String =
        if (messageArg != null) context.getString(messageRes, messageArg)
        else context.getString(messageRes)

    /** 解析弹窗确认按钮文案。 */
    fun resolveActionLabel(context: Context): String = context.getString(actionLabelRes)
}

/**
 * 已解析的口令密封模型（替代原 `IWanPwd` + 7 个分散类）。
 *
 * 纯数据模型，不持有 `Context`、不直接弹 Toast 或操作剪贴板；
 * 执行动作统一交由 [PasscodeExecutor] 处理。
 */
sealed interface Passcode {

    val type: PasscodeType

    /** 获取对应的弹窗文案与按钮文案资源描述。 */
    val presentation: PasscodePresentation

    /** 网页链接（或应用内路由链接）口令。 */
    data class WebLink(val url: String) : Passcode {
        override val type: PasscodeType = PasscodeType.WEB_LINK
        override val presentation: PasscodePresentation = PasscodePresentation(
            messageRes = R.string.you_ve_found_a_link_to_a_web_page,
            actionLabelRes = R.string.open,
        )
    }

    /** 用户主页口令（解析失败时 `userId == INVALID_USER_ID`）。 */
    data class UserProfile(val userId: Int) : Passcode {
        override val type: PasscodeType = PasscodeType.USER_PROFILE
        override val presentation: PasscodePresentation = PasscodePresentation(
            messageRes = R.string.you_ve_discovered_a_mystery_user,
            actionLabelRes = R.string.go_to_the_homepage,
        )

        val isValidUserId: Boolean get() = userId > 0

        companion object {
            const val INVALID_USER_ID = -1
        }
    }

    /** QQ 联系口令（已提取纯数字 QQ 号）。 */
    data class QqContact(val qqNumber: String) : Passcode {
        override val type: PasscodeType = PasscodeType.QQ_CONTACT
        override val presentation: PasscodePresentation = PasscodePresentation(
            messageRes = R.string.you_have_found_a_qq_number,
            actionLabelRes = R.string.add_friends,
            messageArg = qqNumber,
        )
    }

    /** 关于作者口令。 */
    data object AboutAuthor : Passcode {
        override val type: PasscodeType = PasscodeType.ABOUT_AUTHOR
        override val presentation: PasscodePresentation = PasscodePresentation(
            messageRes = R.string.let_s_have_a_cup_of_coffee,
            actionLabelRes = R.string.go_for_a_treat,
        )
    }

    /** 兑换激活码口令（原 `CDKeyWanPwd`）。 */
    data class RedeemActivationCode(val code: String) : Passcode {
        override val type: PasscodeType = PasscodeType.ACTIVATION_CODE
        override val presentation: PasscodePresentation = PasscodePresentation(
            messageRes = R.string.you_ve_found_an_activation_code,
            actionLabelRes = R.string.activate,
        )
    }

    /** 生成激活码口令（仅开发者账号可用，原 `CreateCDKeyWanPwd`）。 */
    data class GenerateActivationCode(val targetUserId: String) : Passcode {
        override val type: PasscodeType = PasscodeType.GENERATE_ACTIVATION_CODE
        override val presentation: PasscodePresentation = PasscodePresentation(
            messageRes = R.string.activation_code_generation_warning,
            actionLabelRes = R.string.copy,
        )
    }

    /** 无法识别的口令（兜底引导至设置/更新页）。 */
    data class Unknown(
        val rawType: String = "",
        val rawContent: String = "",
    ) : Passcode {
        override val type: PasscodeType = PasscodeType.UNKNOWN
        override val presentation: PasscodePresentation = PasscodePresentation(
            messageRes = R.string.you_ve_discovered_a_mysterious_password,
            actionLabelRes = R.string.go_to_update,
        )
    }
}
