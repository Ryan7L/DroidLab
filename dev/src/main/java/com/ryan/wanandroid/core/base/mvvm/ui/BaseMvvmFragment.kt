package com.ryan.wanandroid.core.base.mvvm.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewbinding.ViewBinding
import com.ryan.wanandroid.common.dialog.LoadingDialog
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.utils.ClickHelper
import com.ryan.wanandroid.common.utils.LoadingBarManager
import com.ryan.wanandroid.core.base.mvvm.LoadingState
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.dev.utils.session.UserSessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.greenrobot.eventbus.EventBus

abstract class BaseMvvmFragment : Fragment(), View.OnClickListener {

    protected abstract val vb: ViewBinding

    protected abstract val vm: BaseViewModel

    protected open val isRegisterEventBus: Boolean = false


    private var loadingDialog: LoadingDialog? = null

    private var loadingBarManager: LoadingBarManager? = null

    private var lastUserId: Int? = UserSessionManager.get().loginUser?.wanid

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? {
        return vb.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        registerEventBus()
        observeAuth()
        initViews()
        observeData()
        loadData()

    }


    fun finish() {
        activity?.finish()
    }

    override fun onDestroyView() {
        clearLoading()
        super.onDestroyView()
    }

    protected open fun initViews() {

    }

    protected open fun loadData() {

    }

    override fun onClick(v: View?) {
        if (!interceptClick(v)) {
            ClickHelper.onlyFirstSameView(v) { onSingleClick(it) }
        }
    }

    /**
     * 优先处理点击：返回 true 表示已消费，跳过防抖逻辑。
     * 适用于需要立即响应、不希望被防抖拦截的场景。
     */
    protected open fun interceptClick(v: View?): Boolean = false

    /**
     * 防抖后的点击回调，子类通常只需重写此方法处理点击事件。
     */
    protected open fun onSingleClick(v: View?) {}
    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.loadingState.collectIn(this) { state ->
                        when (state) {
                            is LoadingState.Dialog -> if (state.isVisible) showLoadingDialog() else dismissLoadingDialog()
                            is LoadingState.Bar -> if (state.isVisible) showLoadingBar() else dismissLoadingBar()
                            is LoadingState.Clear -> clearLoading()
                        }
                    }

                addObserver(this)
            }
        }
    }

    protected open fun addObserver(scope: CoroutineScope) {

    }

    // -------------------------------------------------------------------------
    // Auth
    // -------------------------------------------------------------------------

    /**
     * 跟踪登录态变化：
     * - 用 [userId] 而非布尔判断，换账号（A 登出 → B 登入）也会触发回调
     * - 不订阅 SessionExpired：跳转登录只由 Activity 处理，避免 ViewPager 多 Fragment 重复拉起
     */
    private fun observeAuth() {
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                UserSessionManager.get().user.collect { user ->
                    val userId = user?.wanid
                    if (userId == lastUserId) return@collect
                    lastUserId = userId
                    onLoginStateChanged(userId != null)
                }
            }
        }
    }

    /** 登录态发生翻转时回调（登录成功 / 登出 / 会话失效清空 / 换账号）。 */
    protected open fun onLoginStateChanged(loggedIn: Boolean) {}

    private fun showLoadingDialog() {
        if (loadingDialog == null) {
            loadingDialog = LoadingDialog.with(requireContext())
        }
        loadingDialog?.show()
    }

    private fun dismissLoadingDialog() {
        loadingDialog?.dismiss()
    }

    private fun showLoadingBar() {
        if (loadingBarManager == null) {
            loadingBarManager = LoadingBarManager.attach(vb.root)
        }
        loadingBarManager?.show()
    }

    private fun dismissLoadingBar() {
        loadingBarManager?.dismiss()
    }

    private fun clearLoading() {
        loadingDialog?.clear()
        loadingBarManager?.clear()
        loadingBarManager?.detach()
        loadingDialog = null
        loadingBarManager = null
    }

    /**
     * 使用 [DefaultLifecycleObserver] 替代手动重写 onCreate/onDestroy。
     * [isRegisterEventBus] 为 false 时不添加 observer，无额外开销。
     */
    private fun registerEventBus() {
        if (!isRegisterEventBus) return
        viewLifecycleOwner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                EventBus.getDefault().register(this@BaseMvvmFragment)
            }

            override fun onDestroy(owner: LifecycleOwner) {
                EventBus.getDefault().unregister(this@BaseMvvmFragment)
            }
        })
    }

}