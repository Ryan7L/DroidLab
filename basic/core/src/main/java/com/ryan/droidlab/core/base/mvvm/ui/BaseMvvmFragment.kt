package com.ryan.droidlab.core.base.mvvm.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewbinding.ViewBinding
import com.ryan.droidlab.core.base.LazyFragment
import com.ryan.droidlab.core.base.mvvm.LoadingState
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.utils.LoadingBarManager
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.ui.dialog.LoadingDialog
import com.ryan.droidlab.utils.ClickHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.greenrobot.eventbus.EventBus

abstract class BaseMvvmFragment: LazyFragment(), View.OnClickListener {
    override fun getLayoutRes(): Int  = 0

    protected abstract val vb: ViewBinding

    protected abstract val vm: BaseViewModel

    protected open val isRegisterEventBus: Boolean = false


    private var loadingDialog: LoadingDialog? = null

    private var loadingBarManager: LoadingBarManager? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        rootView = vb.root
        return rootView
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        registerEventBus()
        initViews()
        observeData()

    }

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
        if (isFirstVisible){
            loadData()
        }
    }
    fun finish(){
        activity?.finish()
    }
    override fun onDestroyView() {
        clearLoading()
        super.onDestroyView()
    }

    protected open fun initViews(){

    }

    protected open fun loadData(){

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
    private fun observeData(){
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.loadingState.drop(1) // 过滤初始默认状态
                    .collectIn(this) { state ->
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
    protected open fun addObserver(scope: CoroutineScope){

    }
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
            loadingBarManager = LoadingBarManager.attach(rootView)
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