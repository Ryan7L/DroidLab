package com.ryan.wanandroid.module.home.activity

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import androidx.annotation.NonNull
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.google.android.material.appbar.AppBarLayout
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.CopyUtils
import com.ryan.droidlab.utils.LogUtils
import com.ryan.droidlab.utils.RandomUtils
import com.ryan.droidlab.utils.ResUtils
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.BuildConfig
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityUserPageBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.module.home.presenter.UserPagePresenter
import com.ryan.wanandroid.module.home.view.UserPageView
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.UserPageBean
import com.ryan.wanandroid.utils.ImageLoader
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.router.Router
import com.ryan.wanandroid.widget.CollectView
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.listener.OnMultiListener
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import java.util.Random

/**
 * @author CuiZhen
 * @date 2019/5/18
 * GitHub: https://github.com/goweii
 */
class UserPageActivity : BaseActivity<UserPagePresenter, ActivityUserPageBinding>(), UserPageView {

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

    override fun isRegisterEventBus() = true

    override fun initViewBinding(inflater: LayoutInflater) =
        ActivityUserPageBinding.inflate(inflater)

    override fun initPresenter() = UserPagePresenter()

    override fun initView() {
        mUserId = getUserIdFromIntent(intent)

        binding.abc.setOnRightTextClickListener {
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
            val content = ResUtils.getString(R.string.your_friend_has_shared_a_mystery_user_with_you)
            val key = String.format(BuildConfig.WANPWD_FORMAT, BuildConfig.WANPWD_TYPE_USERPAGE, id.toString())
            val s = StringBuilder().append(String.format(content, key))
            LogUtils.d("UserPageActivity", s)
            CopyUtils.copyText(s.toString())
            ToastMaker.showShort(getString(R.string.copied))
        }

        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    currPage = PAGE_START
                    getUserPage(true)
                }
            })
        }

        binding.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = ArticleAdapter().apply {
            setEnableLoadMore(false)
            setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                getUserPage(true)
            }, binding.rv)
            setOnItemClickListener { _, _, position ->
                val item = getArticleItem(position) ?: return@setOnItemClickListener
                UrlOpenUtils.with(item).open(context)
            }
            setOnItemChildViewClickListener(object : ArticleAdapter.OnItemChildViewClickListener {
                override fun onCollectClick(helper: BaseViewHolder, v: CollectView, position: Int) {
                    val item = getArticleItem(position) ?: return
                    if (v.isChecked) {
                        presenter.collect(item, v)
                    } else {
                        presenter.uncollect(item, v)
                    }
                }
            })
        }

        binding.rv.adapter = mAdapter

        MultiStateUtils.setEmptyAndErrorClick(binding.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.toLoading(binding.msv)
                currPage = PAGE_START
                getUserPage(true)
            }
        })

        binding.srl.setOnMultiListener(object : OnMultiListener {
            override fun onHeaderMoving(header: RefreshHeader, isDragging: Boolean, percent: Float, offset: Int, headerHeight: Int, maxDragHeight: Int) {
                binding.ivBlur.layoutParams.height = binding.rlUserInfo.measuredHeight + offset
                binding.ivBlur.requestLayout()
            }

            override fun onHeaderReleased(header: RefreshHeader, headerHeight: Int, maxDragHeight: Int) {}
            override fun onHeaderStartAnimator(header: RefreshHeader, headerHeight: Int, maxDragHeight: Int) {}
            override fun onHeaderFinish(header: RefreshHeader, success: Boolean) {}

            override fun onFooterMoving(footer: RefreshFooter, isDragging: Boolean, percent: Float, offset: Int, footerHeight: Int, maxDragHeight: Int) {
                binding.ivBlur.layoutParams.height = binding.rlUserInfo.measuredHeight - offset
                binding.ivBlur.requestLayout()
            }

            override fun onFooterReleased(footer: RefreshFooter, footerHeight: Int, maxDragHeight: Int) {}
            override fun onFooterStartAnimator(footer: RefreshFooter, footerHeight: Int, maxDragHeight: Int) {}
            override fun onFooterFinish(footer: RefreshFooter, success: Boolean) {}
            override fun onLoadMore(@NonNull refreshLayout: RefreshLayout) {}
            override fun onRefresh(@NonNull refreshLayout: RefreshLayout) {}

            @SuppressLint("RestrictedApi")
            override fun onStateChanged(@NonNull refreshLayout: RefreshLayout, @NonNull oldState: RefreshState, @NonNull newState: RefreshState) {}
        })

        binding.abl.addOnOffsetChangedListener(AppBarLayout.OnOffsetChangedListener { abl, offset ->
            if (Math.abs(offset) == abl.totalScrollRange) {
                binding.abc.titleTextView.alpha = 1f
                binding.abc.setBackgroundColor(ResUtils.getThemeColor(binding.abc, R.attr.colorMainOrSurface))
                binding.rlUserInfo.alpha = 1f
            } else {
                binding.abc.titleTextView.alpha = 0f
                binding.abc.setBackgroundColor(ResUtils.getThemeColor(binding.abc, R.attr.colorTransparent))
                binding.rlUserInfo.alpha = 1f - (Math.abs(offset).toFloat() / abl.totalScrollRange.toFloat())
            }
        })

        binding.ctbl.post {
            binding.ctbl.minimumHeight = binding.abc.actionBar.height
            binding.ctbl.scrimVisibleHeightTrigger = binding.abc.actionBar.height
        }
    }

    override fun loadData() {
        MultiStateUtils.toLoading(binding.msv)
        binding.msvList.visibility = View.GONE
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
                } catch (ignore: Exception) {}
            }
        } else {
            id = intent.getIntExtra("id", id)
        }
        if (id < 0) {
            binding.abc.rightTextView.visibility = View.GONE
        } else {
            binding.abc.rightTextView.visibility = View.VISIBLE
        }
        return id
    }

    fun getUserPage(refresh: Boolean) {
        presenter.getUserPage(mUserId, currPage, refresh)
    }

    override fun getUserPageSuccess(code: Int, data: UserPageBean) {
        MultiStateUtils.toContent(binding.msv)
        currPage = data.shareArticles.curPage + PAGE_START
        if (data.shareArticles.curPage == 1) {
            binding.abc.titleTextView.text = data.coinInfo.username
            ImageLoader.userIcon(binding.civUserIcon, "")
            ImageLoader.userBlur(binding.ivBlur, "")
            binding.tvUserName.text = data.coinInfo.username
            binding.tvUserId.text = "${data.coinInfo.userId}"
            binding.tvUserCoin.text = "${data.coinInfo.coinCount}"
            binding.tvUserRanking.text = "${data.coinInfo.rank}"
            mAdapter.setArticleData(data.shareArticles.datas)
            mAdapter.setEnableLoadMore(true)
            binding.msvList.visibility = View.VISIBLE
            if (data.shareArticles.datas.isNullOrEmpty()) {
                MultiStateUtils.toEmpty(binding.msvList)
            } else {
                MultiStateUtils.toContent(binding.msvList)
            }
        } else {
            mAdapter.addData(data.shareArticles.datas)
            mAdapter.loadMoreComplete()
        }
        if (data.shareArticles.isOver) mAdapter.loadMoreEnd()
        mSmartRefreshUtils.success()
    }

    override fun getUserPageFailed(code: Int, msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
        if (currPage == PAGE_START) MultiStateUtils.toError(binding.msv)
    }
}