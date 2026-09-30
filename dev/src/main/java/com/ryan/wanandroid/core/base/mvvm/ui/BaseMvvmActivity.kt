package com.ryan.wanandroid.core.base.mvvm.ui

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewbinding.ViewBinding
import com.ryan.dev.utils.session.AuthEvent
import com.ryan.dev.utils.session.LoginGate
import com.ryan.dev.utils.session.UserSessionManager
import com.ryan.wanandroid.common.dialog.LoadingDialog
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.utils.ClickHelper
import com.ryan.wanandroid.common.utils.LoadingBarManager
import com.ryan.wanandroid.core.base.mvvm.LoadingState
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.greenrobot.eventbus.EventBus

abstract class BaseMvvmActivity : AppCompatActivity(), View.OnClickListener {

    protected abstract val vb: ViewBinding

    protected abstract val vm: BaseViewModel

    private var loadingDialog: LoadingDialog? = null
    private var loadingBarManager: LoadingBarManager? = null

    protected open val isRegisterEventBus: Boolean = false

    // -------------------------------------------------------------------------
    // Lifecycle
    // -------------------------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initWindowConfig()
        runCatching { setContentView(vb.root) }
        registerEventBus()
        observeAuth()
        initViews()
        loadData()
        observeData()
    }

    protected open fun initWindowConfig() {}

    protected open fun initViews() {}

    protected open fun loadData() {}

    override fun onDestroy() {
        // 在 super.onDestroy() 之前清理，此时 window 尚未 detach，
        // 避免操作已分离的 View/Dialog 抛出 IllegalStateException
        clearLoading()
        super.onDestroy()
    }

    // -------------------------------------------------------------------------
    // Observer
    // -------------------------------------------------------------------------

    protected fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.loadingState
                    .collectIn(this) { state ->
//                        LogUtils.i("Loading",state)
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

    /**
     * 在此处添加业务数据观察。
     *
     * [scope] 已绑定 [Lifecycle.State.STARTED]，每次从后台回到前台会重新执行，
     * 上一次启动的协程会在进入后台时自动取消，无需手动管理。
     *
     * 推荐写法：
     * ```
     * override fun addObserver(scope: CoroutineScope) {
     *     super.addObserver(scope)
     *     scope.launch {
     *         vm.someFlow.collect { ... }
     *     }
     * }
     * ```
     */
    protected open fun addObserver(scope: CoroutineScope) {}

    // -------------------------------------------------------------------------
    // Loading
    // -------------------------------------------------------------------------

    private fun showLoadingDialog() {
        if (loadingDialog == null) {
            loadingDialog = LoadingDialog.with(this)
        }
        loadingDialog?.show()
    }

    private fun dismissLoadingDialog() {
        loadingDialog?.dismiss()
    }

    private fun showLoadingBar() {
        if (loadingBarManager == null) {
            loadingBarManager = LoadingBarManager.attach(window.decorView)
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

    // -------------------------------------------------------------------------
    // Click
    // -------------------------------------------------------------------------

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

    // -------------------------------------------------------------------------
    // Auth
    // -------------------------------------------------------------------------

    private var lastUserId: Int? = UserSessionManager.get().loginUser?.wanid

    /**
     * 跟踪登录态变化：
     * - 用 [userId] 而非布尔判断，换账号（A 登出 → B 登入）也会触发回调
     * - 事件流无 replay，STOPPED 期间的「踢下线」会丢，STARTED 时用 pending 标志补跳
     */
    private fun observeAuth() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // 补上 STOPPED 期间错过的踢下线
                dispatchSessionExpiredIfNeeded()
                launch {
                    UserSessionManager.get().user.collect { user ->
                        val userId = user?.wanid
                        if (userId == lastUserId) return@collect
                        lastUserId = userId
                        onLoginStateChanged(userId != null)
                    }
                }
                launch {
                    UserSessionManager.get().events.collect { event ->
                        if (event == AuthEvent.SessionExpired) {
                            dispatchSessionExpiredIfNeeded()
                        }
                    }
                }
            }
        }
    }

    /**
     * 原子消费 pending 标志，保证一次踢下线只跳一次登录页。
     * 子类重写 [onSessionExpired] 时也应通过本方法分发，避免重复触发。
     */
    private fun dispatchSessionExpiredIfNeeded() {
        if (!UserSessionManager.get().consumeSessionExpiredRedirect()) return
        if (isFinishing || isDestroyed) return
        onSessionExpired()
    }

    /** 登录态发生翻转时回调（登录成功 / 登出 / 会话失效清空 / 换账号）。 */
    protected open fun onLoginStateChanged(loggedIn: Boolean) {}

    /** 服务端会话失效时回调，默认跳转登录页，子类可重写自定义行为。 */
    protected open fun onSessionExpired() {
        LoginGate.requireLogin(this)
    }

    // -------------------------------------------------------------------------
    // EventBus
    // -------------------------------------------------------------------------

    /**
     * 使用 [DefaultLifecycleObserver] 替代手动重写 onCreate/onDestroy。
     * [isRegisterEventBus] 为 false 时不添加 observer，无额外开销。
     */
    private fun registerEventBus() {
        if (!isRegisterEventBus) return
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                EventBus.getDefault().register(this@BaseMvvmActivity)
            }

            override fun onDestroy(owner: LifecycleOwner) {
                EventBus.getDefault().unregister(this@BaseMvvmActivity)
            }
        })
    }
}