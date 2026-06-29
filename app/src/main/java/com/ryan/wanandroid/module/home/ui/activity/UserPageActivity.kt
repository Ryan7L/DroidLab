package com.ryan.wanandroid.module.home.ui.activity

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.view.View
import androidx.activity.viewModels
import androidx.annotation.NonNull
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.google.android.material.appbar.AppBarLayout
import com.ryan.devdroid.common.core.router.Router
import com.ryan.devdroid.common.ext.copy
import com.ryan.devdroid.common.widget.CollectView
import com.ryan.wanandroid.BuildConfig
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.core.utils.SmartRefreshUtils
import com.ryan.wanandroid.core.utils.ext.collectIn
import com.ryan.wanandroid.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.ActivityUserPageBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.module.home.vm.UserPageViewModel
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter
import com.ryan.wanandroid.module.main.model.UserPageBean
import com.ryan.wanandroid.utils.ImageLoader
import com.ryan.wanandroid.utils.LogUtils
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RandomUtils
import com.ryan.wanandroid.utils.ResUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.listener.SimpleListener
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.listener.OnMultiListener
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import java.util.Random

/**
 * @author CuiZhen
 * @date 2019/5/18
 * GitHub: https://github.com/goweii
 */
class UserPageActivity : BaseMvvmActivity() {
    
    override val vb: ActivityUserPageBinding by viewBinding(ActivityUserPageBinding::inflate)
    override val vm: UserPageViewModel by viewModels()
    
    companion object {
        private const val PAGE_START = 1
        
        @JvmStatic
        fun start(context: Context, userId: Int) {
            val intent = Intent(context, UserPageActivity::class.java).apply {
                putExtra("id", userId)
            }
            context.startActivity(intent)
        }
    }
    
    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: ArticleAdapter
    
    private var currPage = PAGE_START
    private var mUserId = -1
    
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCollectionEvent(event: CollectionEvent) {
        if (event.articleId == -1) return
        mAdapter.notifyCollectionEvent(event)
    }
    
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onLoginEvent(event: LoginEvent) {
        if (event.isLogin) {
            currPage = PAGE_START
            getUserPage(true)
        } else {
            mAdapter.notifyAllUnCollect()
        }
    }
    
    override val isRegisterEventBus: Boolean
        get() = true
    
    override fun initViews() {
        mUserId = getUserIdFromIntent(intent)
        
        vb.abc.setOnRightTextClickListener {
            val userId = mUserId.toString()
            val salt = RandomUtils.randomLetter(10 - userId.length)
            val id = StringBuilder()
            val random = Random()
            var remainSalt = salt
            for (i in userId.indices) {
                val l = userId.length - i
                var maxi = remainSalt.length - l - 1
                if (maxi < 2) maxi = 2
                val ii = random.nextInt(maxi)
                id.append(remainSalt.substring(0, ii))
                id.append(userId[i])
                remainSalt = remainSalt.substring(ii)
            }
            id.append(remainSalt)
            val content =
                ResUtils.getString(R.string.your_friend_has_shared_a_mystery_user_with_you)
            val key = String.format(
                BuildConfig.WANPWD_FORMAT,
                BuildConfig.WANPWD_TYPE_USERPAGE,
                id.toString()
            )
            val s = StringBuilder().append(String.format(content, key))
            LogUtils.d("UserPageActivity", s)
            s.toString().copy()
            ToastMaker.showShort(getString(R.string.copied))
        }
        
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    currPage = PAGE_START
                    getUserPage(true)
                }
            })
        }
        
        vb.rv.layoutManager = LinearLayoutManager(this)
        
        mAdapter = ArticleAdapter().apply {
            setEnableLoadMore(false)
            setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                getUserPage(true)
            }, vb.rv)
            setOnItemClickListener { _, _, position ->
                val item = getArticleItem(position) ?: return@setOnItemClickListener
                UrlOpenUtils.with(item).open(this@UserPageActivity)
            }
            setOnItemChildViewClickListener(object : ArticleAdapter.OnItemChildViewClickListener {
                override fun onCollectClick(helper: BaseViewHolder, v: CollectView, position: Int) {
                    val item = getArticleItem(position) ?: return
                    if (v.isChecked) {
                        vm.collect(item, v)
                    } else {
                        vm.uncollect(item, v)
                    }
                }
            })
        }
        
        vb.rv.adapter = mAdapter
        
        MultiStateUtils.setEmptyAndErrorClick(vb.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.toLoading(vb.msv)
                currPage = PAGE_START
                getUserPage(true)
            }
        })
        
        vb.srl.setOnMultiListener(object : OnMultiListener {
            override fun onHeaderMoving(
                header: RefreshHeader,
                isDragging: Boolean,
                percent: Float,
                offset: Int,
                headerHeight: Int,
                maxDragHeight: Int
            ) {
                vb.ivBlur.layoutParams.height = vb.rlUserInfo.measuredHeight + offset
                vb.ivBlur.requestLayout()
            }
            
            override fun onHeaderReleased(
                header: RefreshHeader,
                headerHeight: Int,
                maxDragHeight: Int
            ) {
            }
            
            override fun onHeaderStartAnimator(
                header: RefreshHeader,
                headerHeight: Int,
                maxDragHeight: Int
            ) {
            }
            
            override fun onHeaderFinish(header: RefreshHeader, success: Boolean) {}
            
            override fun onFooterMoving(
                footer: RefreshFooter,
                isDragging: Boolean,
                percent: Float,
                offset: Int,
                footerHeight: Int,
                maxDragHeight: Int
            ) {
                vb.ivBlur.layoutParams.height = vb.rlUserInfo.measuredHeight - offset
                vb.ivBlur.requestLayout()
            }
            
            override fun onFooterReleased(
                footer: RefreshFooter,
                footerHeight: Int,
                maxDragHeight: Int
            ) {
            }
            
            override fun onFooterStartAnimator(
                footer: RefreshFooter,
                footerHeight: Int,
                maxDragHeight: Int
            ) {
            }
            
            override fun onFooterFinish(footer: RefreshFooter, success: Boolean) {}
            override fun onLoadMore(@NonNull refreshLayout: RefreshLayout) {}
            override fun onRefresh(@NonNull refreshLayout: RefreshLayout) {}
            
            @SuppressLint("RestrictedApi")
            override fun onStateChanged(
                @NonNull refreshLayout: RefreshLayout,
                @NonNull oldState: RefreshState,
                @NonNull newState: RefreshState
            ) {
            }
        })
        
        vb.abl.addOnOffsetChangedListener(AppBarLayout.OnOffsetChangedListener { abl, offset ->
            if (Math.abs(offset) == abl.totalScrollRange) {
                vb.abc.titleTextView.alpha = 1f
                vb.abc.setBackgroundColor(ResUtils.getThemeColor(vb.abc, R.attr.colorMainOrSurface))
                vb.rlUserInfo.alpha = 1f
            } else {
                vb.abc.titleTextView.alpha = 0f
                vb.abc.setBackgroundColor(ResUtils.getThemeColor(vb.abc, R.attr.colorTransparent))
                vb.rlUserInfo.alpha =
                    1f - (Math.abs(offset).toFloat() / abl.totalScrollRange.toFloat())
            }
        })
        
        vb.ctbl.post {
            vb.ctbl.minimumHeight = vb.abc.actionBar.height
            vb.ctbl.scrimVisibleHeightTrigger = vb.abc.actionBar.height
        }
    }
    
    override fun loadData() {
        MultiStateUtils.toLoading(vb.msv)
        vb.msvList.visibility = View.GONE
        currPage = PAGE_START
        getUserPage(false)
    }
    
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val newUserId = getUserIdFromIntent(intent)
        if (mUserId != newUserId) {
            loadData()
        }
    }
    
    private fun getUserIdFromIntent(intent: Intent): Int {
        var id = mUserId
        val uri = Router.getUriFrom(intent)
        if (uri != null) {
            val userId = uri.getQueryParameter("id")
            if (userId != null) {
                try {
                    id = userId.toInt()
                } catch (ignore: Exception) {
                }
            }
        } else {
            id = intent.getIntExtra("id", id)
        }
        if (id < 0) {
            vb.abc.rightTextView.visibility = View.GONE
        } else {
            vb.abc.rightTextView.visibility = View.VISIBLE
        }
        return id
    }
    
    fun getUserPage(refresh: Boolean) {
        vm.getUserPage(mUserId, currPage, refresh)
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.userPageState.collectIn(scope) {
            it?.onSuccess { data ->
                getUserPageSuccess(data)
            }?.onFailure { e ->
                getUserPageFailed(e.message ?: "未知错误")
            }
        }
    }
    
    private fun getUserPageSuccess(data: UserPageBean) {
        MultiStateUtils.toContent(vb.msv)
        currPage = data.shareArticles.curPage + PAGE_START
        if (data.shareArticles.curPage == 1) {
            vb.abc.titleTextView.text = data.coinInfo.username
            ImageLoader.userIcon(vb.civUserIcon, "")
            ImageLoader.userBlur(vb.ivBlur, "")
            vb.tvUserName.text = data.coinInfo.username
            vb.tvUserId.text = "${data.coinInfo.userId}"
            vb.tvUserCoin.text = "${data.coinInfo.coinCount}"
            vb.tvUserRanking.text = "${data.coinInfo.rank}"
            mAdapter.setArticleData(data.shareArticles.datas)
            mAdapter.setEnableLoadMore(true)
            vb.msvList.visibility = View.VISIBLE
            if (data.shareArticles.datas.isNullOrEmpty()) {
                MultiStateUtils.toEmpty(vb.msvList)
            } else {
                MultiStateUtils.toContent(vb.msvList)
            }
        } else {
            mAdapter.addData(data.shareArticles.datas)
            mAdapter.loadMoreComplete()
        }
        if (data.shareArticles.isOver) mAdapter.loadMoreEnd()
        mSmartRefreshUtils.success()
    }
    
    private fun getUserPageFailed(msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
        if (currPage == PAGE_START) MultiStateUtils.toError(vb.msv)
    }
}