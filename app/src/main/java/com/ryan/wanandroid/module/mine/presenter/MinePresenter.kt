package com.ryan.wanandroid.module.mine.presenter

import android.text.TextUtils
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.mine.model.MineRequest
import com.ryan.wanandroid.module.mine.model.UserInfoBean
import com.ryan.wanandroid.module.mine.view.MineView
import com.ryan.wanandroid.utils.CookieUtils
import com.ryan.wanandroid.utils.UserUtils
import io.reactivex.Observable
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.schedulers.Schedulers
import org.jsoup.Jsoup
import per.goweii.rxhttp.request.exception.ExceptionHandle
import java.util.regex.Pattern

class MinePresenter : BasePresenter<MineView>() {

    var mUserInfoBean: UserInfoBean? = null

    fun getUserInfo() {
        addToRxLife(MineRequest.getUserInfo(object : RequestListener<UserInfoBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: UserInfoBean) {
                mUserInfoBean = data
                if (isAttach) getBaseView().getUserInfoSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) getBaseView().getUserInfoFail(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }

    fun getMessageUnreadCount() {
        if (!UserUtils.getInstance().isLogin()) {
            if (isAttach) getBaseView().getMessageUnreadCountSuccess(0)
            return
        }
        addToRxLife(MineRequest.getMessageUnreadCount(object : RequestListener<Int> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: Int) {
                if (isAttach) getBaseView().getMessageUnreadCountSuccess(data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) getBaseView().getMessageUnreadCountSuccess(0)
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }

    fun getNotificationCount() {
        if (!UserUtils.getInstance().isLogin()) {
            if (isAttach) getBaseView().getMessageUnreadCountSuccess(0)
            return
        }
        Observable.create<Int> { emitter ->
            val url = "https://www.wanandroid.com/"
            val cookies = CookieUtils.loadForUrl(url)
            if (cookies.isNullOrEmpty()) {
                emitter.onNext(0)
                emitter.onComplete()
                return@create
            }
            val map = cookies.associate { it.name() to it.value() }
            val document = Jsoup.connect("https://www.wanandroid.com/")
                .cookies(map)
                .get()

            var num: String? = null
            try {
                num = document.getElementsByClass("header_inbox")[0]
                    .getElementsByTag("a")[0]
                    .getElementsByTag("i")[0]
                    .ownText()
            } catch (ignore: Exception) {}

            if (TextUtils.isEmpty(num)) {
                try {
                    val pattern = Pattern.compile("你有([0-9]*)条未读消息")
                    val text = document.getElementsByClass("lead_list")[0]
                        .getElementsMatchingOwnText(pattern)[0]
                        .ownText()
                    val matcher = pattern.matcher(text)
                    if (matcher.find()) {
                        num = matcher.group(1)
                    }
                } catch (ignore: Exception) {}
            }

            val count = if (!TextUtils.isEmpty(num)) num!!.toInt() else 0
            emitter.onNext(count)
            emitter.onComplete()
        }
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(
                { count ->
                    if (isAttach) getBaseView().getMessageUnreadCountSuccess(count)
                },
                {
                    if (isAttach) getBaseView().getMessageUnreadCountSuccess(0)
                }
            ).also { addToRxLife(it) }
    }
}