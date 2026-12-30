package per.goweii.wanandroid.feature.main.dialog

import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import android.widget.RelativeLayout
import android.widget.ImageView
import android.content.Context
import android.view.View
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.graphics.createBitmap
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSnapHelper
import androidx.recyclerview.widget.RecyclerView
import coil3.request.Disposable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import per.goweii.codex.encoder.CodeEncoder
import per.goweii.codex.processor.zxing.ZXingEncodeQRCodeProcessor
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.permission.PermissionHelper
import per.goweii.wanandroid.core.util.bitmap.BitmapUtils
import per.goweii.wanandroid.core.util.shareBitmapAsync
import per.goweii.wanandroid.databinding.DialogArticleShareBinding
import per.goweii.wanandroid.databinding.ItemArticleShareCoverBinding
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.motion.applyOverlayMotion

/**
 * 文章分享卡片 M3 全屏弹窗（[BaseBindingDialogFragment] + Edge-to-Edge 系统栏避让 + Coil 3 软位图）。
 */
class ArticleShareDialog :
    BaseBindingDialogFragment<DialogArticleShareBinding>(DialogArticleShareBinding::inflate) {

    override val fullScreenEdgeToEdge: Boolean = true

    private val allCovers = arrayListOf<String?>()
    private var curCover: String? = null
    private var coverRequest: Disposable? = null
    private var renderedCover: String? = null
    private var articleTitle: String = ""
    private var articleDesc: String = ""
    private var articleUrl: String = ""

    private val hasCover: Boolean
        get() = allCovers.any { !it.isNullOrBlank() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val args = arguments
        if (args == null) {
            dismissAllowingStateLoss()
            return
        }
        allCovers.clear()
        allCovers.add(null)
        args.getStringArrayList(ARG_COVERS)
            ?.filter { it.isNotBlank() }
            ?.distinct()
            ?.forEach { allCovers.add(it) }
        articleTitle = args.getString(ARG_TITLE).orEmpty()
        articleDesc = args.getString(ARG_DESC).orEmpty()
        articleUrl = args.getString(ARG_URL).orEmpty()
        curCover = savedInstanceState?.getString(STATE_CUR_COVER)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_CUR_COVER, curCover)
    }

    override fun applyInsets() {
        binding.dialogArticleShareSrlContent.applySystemBarsPadding(left = true, top = true, right = true)
        binding.dialogArticleShareLlBottom.applySystemBarsPadding(left = true, right = true, bottom = true)
    }

    override fun initView(savedInstanceState: Bundle?) {
        applyOverlayMotion(savedInstanceState)
        binding.dialogArticleShareLlCard.setOnClickListener {
            dismissAllowingStateLoss()
        }
        binding.dialogArticleShareFlCard.setOnClickListener { /* 点击卡片不关闭弹窗 */ }
        binding.dialogArticleShareLlAlbum.setOnClickListener {
            val bitmap = createCardBitmap() ?: return@setOnClickListener
            dismissAllowingStateLoss()
            saveBitmap(bitmap)
        }
        binding.dialogArticleShareLlShare.setOnClickListener {
            val bitmap = createCardBitmap() ?: return@setOnClickListener
            dismissAllowingStateLoss()
            shareBitmap(bitmap)
        }

        binding.dialogArticleShareLlBottom.addOnLayoutChangeListener { bottomBar, _, _, _, _, _, _, _, _ ->
            if (view != null && binding.dialogArticleShareLlCard.paddingBottom != bottomBar.height) {
                binding.dialogArticleShareLlCard.updatePadding(bottom = bottomBar.height)
            }
        }

        if (hasCover) {
            binding.dialogArticleShareRvCovers.isVisible = true
            binding.dialogArticleShareRvCovers.layoutManager =
                LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            binding.dialogArticleShareRvCovers.itemAnimator = null
            binding.dialogArticleShareRvCovers.adapter = CoverAdapter()
            LinearSnapHelper().attachToRecyclerView(binding.dialogArticleShareRvCovers)
        } else {
            binding.dialogArticleShareRvCovers.isVisible = false
        }

        binding.dialogArticleShareTvTitle.text = articleTitle
        binding.dialogArticleShareTvDesc.isVisible = articleDesc.isNotBlank()
        binding.dialogArticleShareTvDesc.text = articleDesc
        CodeEncoder(ZXingEncodeQRCodeProcessor()).encode(
            articleUrl,
            { bitmap ->
                if (view != null) {
                    binding.dialogArticleShareIvQrcode.setImageBitmap(bitmap)
                }
            },
            {},
        )

        bindCurCover(animate = false)
    }

    override fun onDestroyView() {
        coverRequest?.dispose()
        coverRequest = null
        binding.dialogArticleShareIvCover.animate().cancel()
        binding.dialogArticleShareFlCard.animate().cancel()
        renderedCover = null
        binding.dialogArticleShareRvCovers.adapter = null
        super.onDestroyView()
    }

    private fun bindCurCover(animate: Boolean) {
        coverRequest?.dispose()
        setExportEnabled(false)
        val coverUrl = curCover
        if (coverUrl.isNullOrBlank()) {
            renderCover(null, null, animate)
            return
        }
        coverRequest = ImageLoader.loadBitmap(
            context = requireContext(),
            data = coverUrl,
            allowHardware = false,
            onSuccess = { bitmap ->
                if (view != null && curCover == coverUrl) renderCover(coverUrl, bitmap, animate)
            },
            onError = {
                if (view != null && curCover == coverUrl) {
                    val failed = allCovers.indexOf(coverUrl)
                    curCover = renderedCover
                    setExportEnabled(true)
                    notifySelection(failed, allCovers.indexOf(curCover))
                }
            },
        )
    }

    private fun renderCover(url: String?, bitmap: Bitmap?, animate: Boolean) {
        renderedCover = url
        val image = binding.dialogArticleShareIvCover
        val card = binding.dialogArticleShareFlCard
        val motion = UiMotion(card.context)
        val oldY = card.y
        image.animate().cancel()
        card.animate().cancel()
        image.alpha = 1f
        card.translationY = 0f
        image.setImageBitmap(bitmap)
        image.isVisible = bitmap != null
        // 等待封面尺寸应用到卡片，导出不必等待淡入结束。
        card.doOnPreDraw {
            if (view != null && curCover == url && renderedCover == url) setExportEnabled(true)
        }
        if (!animate || !card.isLaidOut || !motion.enabled) return
        if (bitmap != null) {
            image.alpha = 0f
            image.animate().alpha(1f).setDuration(motion.short).setInterpolator(motion.standard).start()
        }
        card.doOnPreDraw {
            if (view == null || curCover != url) return@doOnPreDraw
            card.translationY = oldY - card.top
            card.animate().translationY(0f).setDuration(motion.medium).setInterpolator(motion.enter).start()
        }
    }

    private fun notifySelection(old: Int, new: Int) {
        val adapter = binding.dialogArticleShareRvCovers.adapter ?: return
        if (old >= 0) adapter.notifyItemChanged(old, true)
        if (new >= 0) adapter.notifyItemChanged(new, true)
    }

    private fun setExportEnabled(enabled: Boolean) {
        binding.dialogArticleShareLlAlbum.isEnabled = enabled
        binding.dialogArticleShareLlShare.isEnabled = enabled
    }

    private fun createCardBitmap(): Bitmap? {
        if (curCover != renderedCover) return null
        val cardView = binding.dialogArticleShareFlCard
        if (cardView.width <= 0 || cardView.height <= 0) return null
        val bitmap = createBitmap(cardView.width, cardView.height, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        // 截图始终使用原始封面透明度，不能把淡入中间帧写入分享图片。
        val cover = binding.dialogArticleShareIvCover
        val opacity = cover.alpha
        try {
            cover.alpha = 1f
            cardView.draw(canvas)
        } finally {
            cover.alpha = opacity
        }
        return bitmap
    }

    private fun shareBitmap(bitmap: Bitmap) {
        val hostActivity = activity ?: run {
            bitmap.recycle()
            return
        }
        hostActivity.shareBitmapAsync(bitmap)
    }

    private fun saveBitmap(bitmap: Bitmap) {
        val hostActivity = activity ?: run {
            bitmap.recycle()
            return
        }
        PermissionHelper.requestStorage(hostActivity, object : PermissionHelper.PermissionCallback {
            override fun onGranted() {
                hostActivity.lifecycleScope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        try {
                            BitmapUtils.saveGallery(
                                bitmap,
                                "${BitmapUtils.FILE_NAME_PREFIX}${System.currentTimeMillis()}",
                            )
                        } finally {
                            if (!bitmap.isRecycled) {
                                bitmap.recycle()
                            }
                        }
                    }
                    ToastMaker.showShort(
                        hostActivity.getString(
                            if (saved) R.string.save_successful else R.string.save_failed,
                        ),
                    )
                }
            }

            override fun onDenied() {
                ToastMaker.showShort(hostActivity.getString(R.string.authorization_failed))
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        })
    }

    private inner class CoverAdapter : RecyclerView.Adapter<CoverAdapter.CoverHolder>() {
        override fun getItemCount(): Int = allCovers.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CoverHolder {
            val itemBinding = ItemArticleShareCoverBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            )
            return CoverHolder(itemBinding)
        }

        override fun onBindViewHolder(holder: CoverHolder, position: Int, payloads: MutableList<Any>) {
            if (payloads.isEmpty()) onBindViewHolder(holder, position)
            else holder.itemBinding.rlCover.isSelected = allCovers[position] == curCover
        }

        override fun onBindViewHolder(holder: CoverHolder, position: Int) {
            val url = allCovers[position]
            if (!url.isNullOrEmpty()) {
                holder.itemBinding.tvNone.isVisible = false
                holder.itemBinding.ivCover.isVisible = true
                ImageLoader.image(holder.itemBinding.ivCover, url)
            } else {
                holder.itemBinding.tvNone.isVisible = true
                holder.itemBinding.ivCover.isVisible = false
                holder.itemBinding.ivCover.setImageBitmap(null)
            }
            holder.itemBinding.rlCover.isSelected = url == curCover
        }

        private inner class CoverHolder(
            val itemBinding: ItemArticleShareCoverBinding,
        ) : RecyclerView.ViewHolder(itemBinding.root) {
            init {
                itemBinding.rlCover.setOnClickListener {
                    val pos = bindingAdapterPosition
                    if (pos == RecyclerView.NO_POSITION) return@setOnClickListener
                    if (curCover == allCovers[pos]) return@setOnClickListener
                    val old = allCovers.indexOf(curCover)
                    curCover = allCovers[pos]
                    notifySelection(old, pos)
                    bindCurCover(animate = true)
                }
            }
        }
    }

    companion object {
        private const val TAG = "ArticleShareDialog"
        private const val ARG_COVERS = "arg_covers"
        private const val ARG_TITLE = "arg_title"
        private const val ARG_DESC = "arg_desc"
        private const val ARG_URL = "arg_url"
        private const val STATE_CUR_COVER = "state_cur_cover"

        @JvmStatic
        fun show(
            context: Context,
            covers: List<String?>?,
            title: String,
            desc: String,
            url: String,
        ) {
            ArticleShareDialog().apply {
                arguments = Bundle().apply {
                    putStringArrayList(
                        ARG_COVERS,
                        ArrayList(covers.orEmpty().filterNotNull()),
                    )
                    putString(ARG_TITLE, title)
                    putString(ARG_DESC, desc)
                    putString(ARG_URL, url)
                }
            }.showSafely(context, TAG)
        }
    }
}
