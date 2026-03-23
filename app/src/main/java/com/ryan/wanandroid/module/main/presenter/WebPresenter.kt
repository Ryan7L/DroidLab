package com.ryan.wanandroid.module.main.presenter

import android.text.TextUtils
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.R
import com.ryan.wanandroid.db.executor.ReadLaterExecutor
import com.ryan.wanandroid.db.executor.ReadRecordExecutor
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.db.model.ReadRecordModel
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.ReadRecordAddedEvent
import com.ryan.wanandroid.event.ReadRecordUpdateEvent
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.CollectArticleEntity
import com.ryan.wanandroid.module.main.model.CollectionLinkBean
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.main.view.WebView
import per.goweii.rxhttp.request.base.BaseBean
import per.goweii.rxhttp.request.exception.ExceptionHandle

/**
 * @author CuiZhen
 * @date 2019/5/20
 * GitHub: https://github.com/goweii
 */
class WebPresenter : BasePresenter<WebView>() {

    private val mCollectedList = ArrayList<CollectArticleEntity>(1)
    private val mReadLaterList = ArrayList<ReadLaterModel>(1)

    private var mReadLaterExecutor: ReadLaterExecutor? = null
    private var mReadRecordExecutor: ReadRecordExecutor? = null

    override fun attach(baseView: WebView) {
        super.attach(baseView)
        mReadLaterExecutor = ReadLaterExecutor()
        mReadRecordExecutor = ReadRecordExecutor()
    }

    override fun detach() {
        mReadLaterExecutor?.destroy()
        mReadRecordExecutor?.destroy()
        super.detach()
    }

    fun addReadLater(model: ReadLaterModel) {
        if (findReadLater(model.link) != null) return
        mReadLaterList.add(model)
    }

    fun removeReadLater(url: String) {
        val iterator = mReadLaterList.iterator()
        while (iterator.hasNext()) {
            if (TextUtils.equals(iterator.next().link, url)) {
                iterator.remove()
            }
        }
    }

    fun addCollected(entity: CollectArticleEntity) {
        if (findCollected(entity.url) != null) return
        mCollectedList.add(entity)
    }

    fun findReadLater(url: String): ReadLaterModel? {
        for (model in mReadLaterList) {
            if (TextUtils.equals(model.link, url)) return model
        }
        return null
    }

    fun findCollected(url: String): CollectArticleEntity? {
        for (entity in mCollectedList) {
            if (TextUtils.equals(entity.url, url)) return entity
        }
        return null
    }

    fun collect(entity: CollectArticleEntity) {
        if (entity.isCollect) {
            addCollected(entity)
            if (isAttach) baseView.collectSuccess(entity)
            return
        }
        if (entity.articleId > 0) {
            collectArticle(entity.articleId, entity)
        } else {
            if (TextUtils.isEmpty(entity.author)) {
                collectLink(entity.title, entity.url, entity)
            } else {
                collectArticle(entity.title, entity.author, entity.url, entity)
            }
        }
    }

    fun uncollect(entity: CollectArticleEntity) {
        if (!entity.isCollect) {
            if (isAttach) baseView.uncollectSuccess(entity)
            return
        }
        if (entity.articleId > 0) {
            uncollectArticle(entity.articleId, entity)
        } else {
            uncollectLink(entity.collectId, entity)
        }
    }

    private fun collectArticle(id: Int, entity: CollectArticleEntity) {
        addToRxLife(MainRequest.collectArticle(id, object : RequestListener<BaseBean> {
            override fun onStart() { showLoadingBar() }

            override fun onSuccess(code: Int, data: BaseBean) {
                CollectionEvent.postCollectWithArticleId(id)
                entity.setCollect(true)
                addCollected(entity)
                if (isAttach) baseView.collectSuccess(entity)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.collectFailed(msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() { dismissLoadingBar() }
        }))
    }

    private fun uncollectArticle(id: Int, entity: CollectArticleEntity) {
        addToRxLife(MainRequest.uncollectArticle(id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                CollectionEvent.postUnCollectWithArticleId(id)
                entity.setCollect(false)
                if (isAttach) baseView.uncollectSuccess(entity)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.uncollectFailed(msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }

    private fun collectArticle(title: String, author: String, link: String, entity: CollectArticleEntity) {
        addToRxLife(MainRequest.collectArticle(title, author, link, object : RequestListener<ArticleBean> {
            override fun onStart() { showLoadingBar() }

            override fun onSuccess(code: Int, data: ArticleBean) {
                CollectionEvent.postCollectWithCollectId(data.id)
                entity.setArticleId(data.id)
                entity.setCollect(true)
                addCollected(entity)
                if (isAttach) baseView.collectSuccess(entity)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.collectFailed(msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() { dismissLoadingBar() }
        }))
    }

    private fun collectLink(title: String, link: String, entity: CollectArticleEntity) {
        addToRxLife(MainRequest.collectLink(title, link, object : RequestListener<CollectionLinkBean> {
            override fun onStart() { showLoadingBar() }

            override fun onSuccess(code: Int, data: CollectionLinkBean) {
                CollectionEvent.postCollectWithCollectId(data.id)
                entity.setCollectId(data.id)
                entity.setCollect(true)
                addCollected(entity)
                if (isAttach) baseView.collectSuccess(entity)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.collectFailed(msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() { dismissLoadingBar() }
        }))
    }

    private fun uncollectLink(id: Int, entity: CollectArticleEntity) {
        addToRxLife(MainRequest.uncollectLink(id, object : RequestListener<BaseBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: BaseBean) {
                CollectionEvent.postUncollectWithCollectId(id)
                entity.setCollect(false)
                if (isAttach) baseView.uncollectSuccess(entity)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.uncollectFailed(msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }

    fun addReadLater(link: String, title: String) {
        mReadLaterExecutor?.add(link, title,
            object : SimpleCallback<ReadLaterModel> {
                override fun onResult(data: ReadLaterModel) {
                    addReadLater(data)
                    ToastMaker.showShort(context.getString(R.string.added_to_my_bookmarks))
                }
            },
            object : SimpleListener {
                override fun onResult() {
                    ToastMaker.showShort(context.getString(R.string.failed_to_add_my_bookmarks))
                }
            }
        )
    }

    fun deleteReadLater(link: String) {
        mReadLaterExecutor?.remove(link,
            object : SimpleListener {
                override fun onResult() {
                    removeReadLater(link)
                    ToastMaker.showShort(context.getString(R.string.moved_out_of_my_bookmarks))
                }
            },
            object : SimpleListener {
                override fun onResult() {
                    ToastMaker.showShort(context.getString(R.string.failed_to_move_out_of_my_bookmarks))
                }
            }
        )
    }

    fun isAddedReadLater(link: String) {
        mReadLaterExecutor?.findByLink(link,
            object : SimpleCallback<List<ReadLaterModel>> {
                override fun onResult(data: List<ReadLaterModel>) {
                    if (data.isNotEmpty()) {
                        val readLaterModel = data[0]
                        addReadLater(readLaterModel)
                        if (isAttach) baseView.isAddedReadLaterSuccess(readLaterModel)
                    }
                }
            },
            object : SimpleListener {
                override fun onResult() {}
            }
        )
    }

    fun addReadRecord(link: String, title: String, percent: Float) {
        mReadRecordExecutor ?: return
        if (TextUtils.isEmpty(link)) return
        val finalTitle = if (TextUtils.isEmpty(title)) link else title
        mReadRecordExecutor?.add(link, finalTitle, percent,
            object : SimpleCallback<ReadRecordModel> {
                override fun onResult(readRecordModel: ReadRecordModel) {
                    if (readRecordModel.time == readRecordModel.lastTime) {
                        ReadRecordAddedEvent(readRecordModel).post()
                    } else {
                        ReadRecordUpdateEvent(readRecordModel.link).apply {
                            setTime(readRecordModel.lastTime)
                        }.post()
                    }
                }
            },
            object : SimpleListener {
                override fun onResult() {}
            }
        )
    }

    fun updateReadRecordTitle(link: String, title: String) {
        mReadRecordExecutor ?: return
        if (TextUtils.isEmpty(link)) return
        if (TextUtils.isEmpty(title)) return
        if (TextUtils.equals(link, title)) return
        mReadRecordExecutor?.updateTitle(link, title,
            object : SimpleCallback<ReadRecordModel> {
                override fun onResult(readRecordModel: ReadRecordModel) {
                    ReadRecordUpdateEvent(readRecordModel.link).apply {
                        setTitle(readRecordModel.title)
                    }.post()
                }
            },
            object : SimpleListener {
                override fun onResult() {}
            }
        )
    }

    fun updateReadRecordPercent(link: String, percent: Float) {
        mReadRecordExecutor ?: return
        if (TextUtils.isEmpty(link)) return
        val lastTime = System.currentTimeMillis()
        mReadRecordExecutor?.updatePercent(link, percent, lastTime,
            object : SimpleCallback<ReadRecordModel> {
                override fun onResult(readRecordModel: ReadRecordModel) {
                    ReadRecordUpdateEvent(readRecordModel.link).apply {
                        setTime(readRecordModel.lastTime)
                        setPercent(readRecordModel.percent)
                    }.post()
                }
            },
            object : SimpleListener {
                override fun onResult() {}
            }
        )
    }
}