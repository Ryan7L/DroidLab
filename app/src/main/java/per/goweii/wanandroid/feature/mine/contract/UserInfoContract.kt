package per.goweii.wanandroid.feature.mine.contract

import per.goweii.wanandroid.core.base.BasePresenter
import per.goweii.wanandroid.core.base.BaseView
import per.goweii.wanandroid.feature.login.model.UserEntity
import per.goweii.wanandroid.utils.UserUtils

/**
 * @author CuiZhen
 * @date 2020/5/27
 */
interface UserInfoView : BaseView {
    fun gotoLogin()
    fun mineInfoSuccess(userEntity: UserEntity)
}

class UserInfoPresenter : BasePresenter<UserInfoView>() {
    fun mineInfo() {
        if (!UserUtils.getInstance().isLogin) {
            if (isAttach) {
                baseView.gotoLogin()
            }
            return
        }
        UserUtils.getInstance().loginUser.let {
            if (isAttach) {
                baseView.mineInfoSuccess(it)
            }
        }
    }
}
