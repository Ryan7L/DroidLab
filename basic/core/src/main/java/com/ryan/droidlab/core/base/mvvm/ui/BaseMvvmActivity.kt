package com.ryan.droidlab.core.base.mvvm.ui

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewbinding.ViewBinding
import com.ryan.droidlab.core.CoreInit
import com.ryan.droidlab.core.base.mvvm.LoadingState
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.receiver.LoginReceiver
import com.ryan.droidlab.core.utils.LoadingBarManager
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.ui.dialog.LoadingDialog
import com.ryan.droidlab.utils.ClickHelper
import com.ryan.droidlab.utils.LogUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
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
        registerLoginReceiver()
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

    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
//                vm.loadingState
//                    .collectIn(this) { state ->
//                        LogUtils.i("Loading",state)
//                        when (state) {
//                            is LoadingState.Dialog -> if (state.isVisible) showLoadingDialog() else dismissLoadingDialog()
//                            is LoadingState.Bar -> if (state.isVisible) showLoadingBar() else dismissLoadingBar()
//                            is LoadingState.Clear -> clearLoading()
//                        }
//                    }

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

    protected fun showLoadingDialog() {
        if (loadingDialog == null) {
            loadingDialog = LoadingDialog.with(this)
        }
        loadingDialog?.show()
    }

    protected fun dismissLoadingDialog() {
        loadingDialog?.dismiss()
    }

    protected fun showLoadingBar() {
        if (loadingBarManager == null) {
            loadingBarManager = LoadingBarManager.attach(window.decorView)
        }
        loadingBarManager?.show()
    }

    protected fun dismissLoadingBar() {
        loadingBarManager?.dismiss()
    }

    protected fun clearLoading() {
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
    // Login Receiver
    // -------------------------------------------------------------------------

    /**
     * 使用 [DefaultLifecycleObserver] 替代手动重写 onResume/onPause。
     * 注册/注销逻辑内聚，子类无需关心，也不会因忘记 super 调用而产生内存泄漏。
     */
    private fun registerLoginReceiver() {
        var loginReceiver: LoginReceiver? = null
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                loginReceiver = LoginReceiver.register(this@BaseMvvmActivity) { type ->
                    if (type == LoginReceiver.NOT_LOGIN) {
                        CoreInit.getInstance().onGoLoginCallback?.onResult(this@BaseMvvmActivity)
                    }
                }
            }

            override fun onPause(owner: LifecycleOwner) {
                loginReceiver?.unregister()
                loginReceiver = null
            }
        })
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