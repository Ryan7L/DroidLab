package com.ryan.droidlab.core.mvp

import android.os.Bundle
import android.util.SparseArray
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.IdRes
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager

abstract class LazyFragment : Fragment() {

    protected var rootView: View? = null
    protected var mViewCreated = false
    private var mCacheViews: SparseArray<View>? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        if (rootView == null) {
            val layoutId = getLayoutRes()
            if (layoutId > 0) {
                rootView = inflater.inflate(layoutId, container, false)
            }
        }
        mViewCreated = true
        return rootView
    }


    @Suppress("UNCHECKED_CAST")
    fun <V : View> getView(@IdRes id: Int): V? {
        if (mCacheViews == null) {
            mCacheViews = SparseArray()
        }
        var view = mCacheViews?.get(id)
        if (view == null) {
            view = findViewById(id)
            if (view != null) {
                mCacheViews?.put(id, view)
            }
        }
        return view as? V
    }

    fun <V : View> findViewById(@IdRes id: Int): V? {
        return rootView?.findViewById(id)
    }

    protected abstract fun getLayoutRes(): Int

    // ---- LazyFragment 区域 ----
    private var mIsFirstVisible = true
    private var mUserVisible = false

    override fun setUserVisibleHint(isVisibleToUser: Boolean) {
        super.setUserVisibleHint(isVisibleToUser)
        if (mViewCreated) {
            if (isVisibleToUser && !mUserVisible) {
                dispatchUserVisibleHint(true)
            } else if (!isVisibleToUser && mUserVisible) {
                dispatchUserVisibleHint(false)
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityCreated(savedInstanceState: Bundle?) {
        @Suppress("DEPRECATION")
        super.onActivityCreated(savedInstanceState)
        if (!isHidden && userVisibleHint) {
            dispatchUserVisibleHint(true)
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (hidden) {
            dispatchUserVisibleHint(false)
        } else {
            dispatchUserVisibleHint(true)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!mIsFirstVisible) {
            if (!isHidden && !mUserVisible && userVisibleHint) {
                dispatchUserVisibleHint(true)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (mUserVisible && userVisibleHint) {
            dispatchUserVisibleHint(false)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // CacheFragment onDestroyView 逻辑
        rootView = null
        mCacheViews?.clear()
        mCacheViews = null
        mViewCreated = false
        // LazyFragment onDestroyView 逻辑
        mIsFirstVisible = true
    }

    private fun dispatchUserVisibleHint(visible: Boolean) {
        if (visible && !isParentVisible()) return
        if (mUserVisible == visible) return
        mUserVisible = visible
        if (visible) {
            if (mIsFirstVisible) {
                mIsFirstVisible = false
                onVisible(true)
            } else {
                onVisible(false)
            }
            dispatchChildVisibleState(true)
        } else {
            dispatchChildVisibleState(false)
            onInvisible()
        }
    }

    private fun isParentVisible(): Boolean {
        val fragment = parentFragment ?: return true
        return if (fragment is LazyFragment) {
            fragment.isSupportUserVisible()
        } else {
            fragment.isVisible
        }
    }

    private fun isSupportUserVisible() = mUserVisible

    private fun dispatchChildVisibleState(visible: Boolean) {
        val fragments: List<Fragment> = childFragmentManager.fragments
        if (fragments.isNotEmpty()) {
            for (child in fragments) {
                if (child is LazyFragment && !child.isHidden && child.userVisibleHint) {
                    child.dispatchUserVisibleHint(visible)
                }
            }
        }
    }

    protected open fun onVisible(isFirstVisible: Boolean) {}

    protected open fun onInvisible() {}
}