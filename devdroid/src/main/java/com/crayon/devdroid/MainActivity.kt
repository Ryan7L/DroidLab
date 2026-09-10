package com.crayon.devdroid

import android.view.View
import android.widget.AdapterView
import android.widget.Spinner
import androidx.core.view.WindowInsetsCompat
import com.crayon.devdroid.common.base.BaseActivity
import com.crayon.devdroid.databinding.ActivityMainBinding

class MainActivity : BaseActivity() {

    private enum class DemoMode(
        val label: String,
        val edgeMode: EdgeMode
    ) {
        FULL_PADDING("全边距（默认）", EdgeMode.FULL_PADDING),
        STATUS_BAR_ONLY("仅状态栏", EdgeMode.STATUS_BAR_ONLY),
        NAV_BAR_ONLY("仅导航栏", EdgeMode.NAV_BAR_ONLY),
        NONE("不处理 Insets", EdgeMode.NONE),
        FITS_SYSTEM_WINDOWS("fitsSystemWindows", EdgeMode.FULL_PADDING),
        GRADIENT_SCRIM("渐变遮罩", EdgeMode.CUSTOM),
        TRANSPARENT("透明系统栏", EdgeMode.TRANSPARENT)
    }

    override val vb by lazy { ActivityMainBinding.inflate(layoutInflater) }
    override val insetsTargetView: View
        get() = vb.scrollContent

    private lateinit var scrimTop: View
    private lateinit var scrimBottom: View

    override fun initViews() {
        super.initViews()
        scrimTop = vb.scrimTop
        scrimBottom = vb.scrimBottom

        val spinner = vb.spinnerMode
        val entries = DemoMode.entries
        spinner.setSelection(0)
        applyDemoMode(entries[0])

        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?, view: View?, position: Int, id: Long
            ) {
                applyDemoMode(entries[position])
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun applyDemoMode(demoMode: DemoMode) {
        scrimTop.visibility = View.GONE
        scrimBottom.visibility = View.GONE
        vb.tvModeDesc.text = getDesc(demoMode)
        applyEdgeMode(demoMode.edgeMode)
    }

    private fun getDesc(demoMode: DemoMode): String = when (demoMode) {
        DemoMode.FULL_PADDING -> "四边 padding，内容在安全区域内"
        DemoMode.STATUS_BAR_ONLY -> "仅顶部留出状态栏空间"
        DemoMode.NAV_BAR_ONLY -> "仅底部留出导航栏空间"
        DemoMode.NONE -> "不处理 Insets，恢复 XML 原始 padding"
        DemoMode.FITS_SYSTEM_WINDOWS -> "等效于 fitsSystemWindows，四边 padding"
        DemoMode.GRADIENT_SCRIM -> "内容穿透 + 系统栏区域半透明渐变遮罩"
        DemoMode.TRANSPARENT -> "透明系统栏，无底衬无遮罩，全屏穿透"
    }

    override fun onApplyWindowInsets(view: View, insets: WindowInsetsCompat): WindowInsetsCompat {
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        view.setPadding(initialPaddingLeft, initialPaddingTop, initialPaddingRight, initialPaddingBottom)
        scrimTop.layoutParams.height = bars.top
        scrimTop.requestLayout()
        scrimTop.visibility = View.VISIBLE
        scrimBottom.layoutParams.height = bars.bottom
        scrimBottom.requestLayout()
        scrimBottom.visibility = View.VISIBLE
        return insets
    }
}
