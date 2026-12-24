package per.goweii.wanandroid.feature.main.dialog

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.viewpager.widget.PagerAdapter
import androidx.viewpager.widget.ViewPager
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.databinding.DialogImageListPreviewBinding
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.ui.widget.ImagePreviewView

/**
 * 多图全屏预览弹窗（[BaseBindingDialogFragment] + 全屏 Edge-to-Edge + 浅色系统栏图标）。
 */
class ImageListPreviewDialog :
    BaseBindingDialogFragment<DialogImageListPreviewBinding>(DialogImageListPreviewBinding::inflate) {

    override val fullScreenEdgeToEdge: Boolean = true
    override val dimAmount: Float = 1f
    override val darkBackgroundScrim: Boolean = true

    private var imgs: List<String> = emptyList()
    private var initialIndex: Int = 0
    private var imageMenuDialog: ImageMenuDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val args = arguments
        imgs = args?.getStringArrayList(ARG_IMGS).orEmpty()
        initialIndex = args?.getInt(ARG_INDEX, 0) ?: 0
        if (imgs.isEmpty()) {
            dismissAllowingStateLoss()
        }
    }

    override fun applyInsets() {
        binding.dialogImageListPreviewAbc.applySystemBarsPadding(left = true, right = true)
    }

    @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
    override fun initView(savedInstanceState: Bundle?) {
        if (imgs.isEmpty()) return

        binding.dialogImageListPreviewAbc.leftView.setOnClickListener {
            dismissAllowingStateLoss()
        }

        binding.dialogImageListPreviewVp.addOnPageChangeListener(
            object : ViewPager.SimpleOnPageChangeListener() {
                override fun onPageSelected(position: Int) {
                    binding.dialogImageListPreviewAbc.rightView.text = "${position + 1}/${imgs.size}"
                }
            },
        )

        binding.dialogImageListPreviewVp.adapter = object : PagerAdapter() {
            override fun isViewFromObject(v: View, o: Any): Boolean = v === o

            override fun getCount(): Int = imgs.size

            override fun instantiateItem(container: ViewGroup, position: Int): Any {
                val ipv = ImagePreviewView(container.context)
                container.addView(ipv)
                ImageLoader.image(ipv, imgs[position])
                ipv.onImagePreviewListener = object : ImagePreviewView.OnImagePreviewListener {
                    override fun onTap() {
                        dismissAllowingStateLoss()
                    }

                    override fun onTouching1() = Unit
                    override fun onTouching2() = Unit
                    override fun onTouchingUp() = Unit

                    override fun onLongClick() {
                        imageMenuDialog?.dismissAllowingStateLoss()
                        ImageMenuDialog.create(
                            context = requireContext(),
                            iv = ipv,
                            fragmentManager = childFragmentManager,
                        ) {
                            imageMenuDialog = it
                        }
                    }
                }
                return ipv
            }

            override fun destroyItem(container: ViewGroup, position: Int, obj: Any) {
                container.removeView(obj as View)
            }
        }

        val safeIndex = initialIndex.coerceIn(0, imgs.lastIndex)
        binding.dialogImageListPreviewAbc.rightView.text = "${safeIndex + 1}/${imgs.size}"
        binding.dialogImageListPreviewVp.setCurrentItem(safeIndex, false)
    }

    override fun onDestroyView() {
        imageMenuDialog = null
        super.onDestroyView()
    }

    companion object {
        private const val TAG = "ImageListPreviewDialog"
        private const val ARG_IMGS = "arg_imgs"
        private const val ARG_INDEX = "arg_index"

        fun show(context: Context, imgs: List<String>, index: Int = 0) {
            if (imgs.isEmpty()) return
            ImageListPreviewDialog().apply {
                arguments = Bundle().apply {
                    putStringArrayList(ARG_IMGS, ArrayList(imgs))
                    putInt(ARG_INDEX, index)
                }
            }.showSafely(context, TAG)
        }
    }
}
