package com.ryan.wanandroid.feature.main.dialog

import android.animation.Animator
import android.animation.AnimatorSet
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.ext.saveToGallery
import com.ryan.wanandroid.common.ext.share
import com.ryan.wanandroid.common.toast.ToastMaker
import per.goweii.anylayer.Layer
import per.goweii.anylayer.utils.AnimatorHelper

class CardShareDialog(
    context: Context, private var layoutId: Int, private var bindData: (View) -> Unit
) : per.goweii.anylayer.dialog.DialogLayer(context), Layer.AnimatorCreator {
    
    init {
        setContentView(R.layout.dialog_card_share)
        setBackgroundDimDefault()
        setContentAnimator(this)
        addOnClickToDismissListener(R.id.dialog_card_share_rl_content)
        addOnClickToDismissListener(R.id.dialog_card_share_fl_card)
        addOnClickToDismissListener(R.id.dialog_card_share_srl_card)
        addOnClickToDismissListener(R.id.dialog_card_share_nsv_card)
        addOnClickToDismissListener(R.id.dialog_card_share_ll_card)
        addOnClickToDismissListener(R.id.dialog_card_share_ll_btn)
        addOnClickToDismissListener(R.id.dialog_card_share_ll_album)
        addOnClickToDismissListener(R.id.dialog_card_share_ll_share)
        addOnClickToDismissListener({ _, _ ->
            createCardBitmap()?.let { saveBitmap(it) }
        }, R.id.dialog_card_share_iv_album)
        addOnClickToDismissListener({ _, _ ->
            createCardBitmap()?.let { shareBitmap(it) }
        }, R.id.dialog_card_share_iv_share)
    }
    
    override fun createInAnimator(target: View): Animator {
        val nsv_card = requireView<View>(R.id.dialog_card_share_srl_card)
        val ll_btn = requireView<View>(R.id.dialog_card_share_ll_btn)
        val ll_album = requireView<View>(R.id.dialog_card_share_ll_album)
        val ll_share = requireView<View>(R.id.dialog_card_share_ll_share)
        val animator = AnimatorSet()
        animator.playTogether(
            AnimatorHelper.createAlphaInAnim(nsv_card),
            AnimatorHelper.createAlphaInAnim(ll_btn),
            AnimatorHelper.createZoomAlphaInAnim(ll_album, 0.6F),
            AnimatorHelper.createZoomAlphaInAnim(ll_share, 0.6F)
        )
        return animator
    }
    
    override fun createOutAnimator(target: View): Animator {
        val nsv_card = requireView<View>(R.id.dialog_card_share_srl_card)
        val ll_btn = requireView<View>(R.id.dialog_card_share_ll_btn)
        val ll_album = requireView<View>(R.id.dialog_card_share_ll_album)
        val ll_share = requireView<View>(R.id.dialog_card_share_ll_share)
        val animator = AnimatorSet()
        animator.playTogether(
            AnimatorHelper.createAlphaOutAnim(nsv_card),
            AnimatorHelper.createAlphaOutAnim(ll_btn),
            AnimatorHelper.createZoomAlphaOutAnim(ll_album, 0.6F),
            AnimatorHelper.createZoomAlphaOutAnim(ll_share, 0.6F)
        )
        return animator
    }
    
    override fun onAttach() {
        super.onAttach()
        val fl_card = requireView<ViewGroup>(R.id.dialog_card_share_ll_card)
        val view = LayoutInflater.from(activity).inflate(layoutId, fl_card, false)
        view.isClickable = true
        fl_card.removeAllViews()
        fl_card.addView(view)
        bindData.invoke(view)
    }
    
    override fun onDetach() {
        super.onDetach()
        val fl_card = requireView<ViewGroup>(R.id.dialog_card_share_ll_card)
        fl_card.removeAllViews()
    }
    
    private fun createCardBitmap(): Bitmap? {
        val fl_card = requireView<ViewGroup>(R.id.dialog_card_share_ll_card)
        if (fl_card.childCount == 0) return null
        val view = fl_card.getChildAt(0)
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        view.draw(canvas)
        return bitmap
    }
    
    private fun shareBitmap(bitmap: Bitmap) {
        bitmap.share(activity)
    }
    
    private fun saveBitmap(bitmap: Bitmap) {
        XXPermissions.with(activity)
            .permission(PermissionLists.getManageExternalStoragePermission())
            .request { granted, denied ->
                if (denied.isEmpty()) {
                    bitmap.saveToGallery(activity, "wanandroid_app_${System.currentTimeMillis()}")
                        ?.let {
                            ToastMaker.showShort(activity.getString(R.string.save_successful))
                        } ?: run {
                        ToastMaker.showShort(activity.getString(R.string.save_failed))
                    }
                } else {
                    ToastMaker.showShort(activity.getString(R.string.authorization_failed))
                }
                bitmap.recycle()
            }
        
        
    }
    
    
}