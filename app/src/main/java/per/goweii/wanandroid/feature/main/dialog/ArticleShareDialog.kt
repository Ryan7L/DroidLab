package per.goweii.wanandroid.feature.main.dialog

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RelativeLayout
import androidx.core.graphics.createBitmap
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSnapHelper
import androidx.recyclerview.widget.RecyclerView
import per.goweii.codex.encoder.CodeEncoder
import per.goweii.codex.processor.zxing.ZXingEncodeQRCodeProcessor
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.image.CoilImageLoaderHelper
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.permission.PermissionUtils
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.shareBitmap
import per.goweii.wanandroid.core.util.bitmap.BitmapUtils
import per.goweii.wanandroid.databinding.DialogArticleShareBinding
import per.goweii.wanandroid.core.image.ImageLoader

/**
 * 文章分享卡片全屏弹窗（[BaseBindingDialogFragment] + Edge-to-Edge 系统栏避让 + Coil 3 软位图）。
 */
class ArticleShareDialog :
    BaseBindingDialogFragment<DialogArticleShareBinding>(DialogArticleShareBinding::inflate) {

    override val fullScreenEdgeToEdge: Boolean = true

    private val allCovers = arrayListOf<String?>()
    private var curCover: String? = null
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
        binding.dialogArticleShareLlCard.setOnClickListener {
            dismissAllowingStateLoss()
        }
        binding.dialogArticleShareLlAlbum.setOnClickListener {
            val bitmap = createCardBitmap()
            dismissAllowingStateLoss()
            if (bitmap != null) {
                saveBitmap(bitmap)
            }
        }
        binding.dialogArticleShareLlShare.setOnClickListener {
            val bitmap = createCardBitmap()
            dismissAllowingStateLoss()
            if (bitmap != null) {
                shareBitmap(bitmap)
            }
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
            binding.dialogArticleShareRvCovers.adapter = CoverAdapter()
            LinearSnapHelper().attachToRecyclerView(binding.dialogArticleShareRvCovers)
        } else {
            binding.dialogArticleShareRvCovers.isVisible = false
        }

        binding.dialogArticleShareTvTitle.text = articleTitle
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

        bindCurCover()
    }

    private fun bindCurCover() {
        val coverUrl = curCover
        if (coverUrl.isNullOrBlank()) {
            binding.dialogArticleShareIvCover.isVisible = false
        } else {
            CoilImageLoaderHelper.loadBitmap(
                context = requireContext(),
                data = coverUrl,
                allowHardware = false,
                onSuccess = { bitmap ->
                    if (view != null && curCover == coverUrl) {
                        binding.dialogArticleShareIvCover.isVisible = true
                        binding.dialogArticleShareIvCover.setImageBitmap(bitmap)
                    }
                },
            )
        }
    }

    private fun createCardBitmap(): Bitmap? {
        val cardView = binding.dialogArticleShareFlCard
        if (cardView.width <= 0 || cardView.height <= 0) return null
        val bitmap = createBitmap(cardView.width, cardView.height, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        cardView.draw(canvas)
        return bitmap
    }

    private fun shareBitmap(bitmap: Bitmap) {
        val hostActivity = activity ?: return
        hostActivity.shareBitmap(bitmap)
    }

    private fun saveBitmap(bitmap: Bitmap) {
        val hostActivity = activity ?: return
        PermissionUtils.requestStorage(hostActivity, object : PermissionUtils.PermissionCallback {
            override fun onGranted() {
                if (BitmapUtils.saveGallery(bitmap, "wanandroid_app_${System.currentTimeMillis()}")) {
                    ToastMaker.showShort(hostActivity.getString(R.string.save_successful))
                } else {
                    ToastMaker.showShort(hostActivity.getString(R.string.save_failed))
                }
                bitmap.recycle()
            }

            override fun onDenied() {
                ToastMaker.showShort(hostActivity.getString(R.string.authorization_failed))
                bitmap.recycle()
            }
        })
    }

    private inner class CoverAdapter : RecyclerView.Adapter<CoverAdapter.CoverHolder>() {
        override fun getItemCount(): Int = allCovers.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CoverHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.rv_item_article_share_cover, parent, false)
            return CoverHolder(view)
        }

        override fun onBindViewHolder(holder: CoverHolder, position: Int) {
            val url = allCovers[position]
            if (!TextUtils.isEmpty(url)) {
                holder.ivNone.isVisible = false
                ImageLoader.image(holder.ivCover, url)
            } else {
                holder.ivNone.isVisible = true
                holder.ivCover.setImageBitmap(null)
            }
            holder.rlCover.isSelected = TextUtils.equals(url, curCover)
        }

        private inner class CoverHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val rlCover: RelativeLayout = itemView.findViewById(R.id.rl_cover)
            val ivCover: ImageView = itemView.findViewById(R.id.iv_cover)
            val ivNone: ImageView = itemView.findViewById(R.id.iv_none)

            init {
                rlCover.setOnClickListener {
                    val pos = bindingAdapterPosition
                    if (pos == RecyclerView.NO_POSITION) return@setOnClickListener
                    curCover = allCovers[pos]
                    notifyDataSetChanged()
                    bindCurCover()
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
