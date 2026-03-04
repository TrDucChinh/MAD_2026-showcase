package com.proptit.baseapp.common.dialog

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.databinding.DataBindingUtil
import androidx.databinding.ViewDataBinding
import androidx.fragment.app.FragmentManager
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import timber.log.Timber

abstract class BaseBottomSheetDialog<T : ViewDataBinding> : BottomSheetDialogFragment() {
    val mTag: String = this.javaClass.simpleName
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        binding = DataBindingUtil.inflate(inflater, layoutId, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        dialog?.window?.let {
            it.setBackgroundDrawableResource(android.R.color.transparent)
            WindowCompat.setDecorFitsSystemWindows(it, true)
            WindowInsetsControllerCompat(it, binding.root).let { controller ->
                controller.hide(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
        setupData()
        setupUI()
        setupListener()
    }

    protected abstract val layoutId: Int
    protected lateinit var binding: T

    protected open fun setupUI() {}
    protected open fun setupData() {}
    protected open fun setupListener() {}

    override fun show(manager: FragmentManager, tag: String?) {
        try {
            val fragmentTransaction = manager.beginTransaction()
            fragmentTransaction.add(this, mTag)
            fragmentTransaction.commit()
        } catch (e: Exception) {
            Timber.d("Show Dialog Error: $mTag")
        }
    }

    fun show(manager: FragmentManager) {
        try {
            val fragmentTransaction = manager.beginTransaction()
            fragmentTransaction.add(this, mTag)
            fragmentTransaction.commit()
        } catch (e: Exception) {
            Timber.d("Show Dialog Error: $mTag")
        }
    }
}

/*
* package com.bkplus.android.common.dialog

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.databinding.DataBindingUtil
import androidx.databinding.ViewDataBinding
import androidx.fragment.app.FragmentManager
import com.bkplus.android.common.activity.BaseActivityNotRequireVM
import com.bkplus.android.ultis.hideKeyboard
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import timber.log.Timber

abstract class BaseBottomSheetDialog<T : ViewDataBinding> : BottomSheetDialogFragment() {
    protected abstract val layoutId: Int
    protected lateinit var binding: T
    private val mTag: String = this.javaClass.simpleName

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        binding = DataBindingUtil.inflate(inflater, layoutId, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        dialog?.window?.let { w ->
            w.setBackgroundDrawableResource(android.R.color.transparent)
            WindowCompat.setDecorFitsSystemWindows(w, false)
            w.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                        WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
            )
            w.setDimAmount(0.6f)
        }

        applyInsetsForIme(binding.root)

        (dialog as? BottomSheetDialog)?.setOnShowListener { dlg ->
            val bottomSheet =
                (dlg as BottomSheetDialog).findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                    ?: return@setOnShowListener
            val behavior = BottomSheetBehavior.from(bottomSheet)
//            behavior.isFitToContents = true
//            behavior.state = BottomSheetBehavior.STATE_EXPANDED
        }

        setupData()
        setupUI()
        setupListener()
    }
    private fun applyInsetsForIme(target: View) {
        ViewCompat.setOnApplyWindowInsetsListener(target) { v, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())

            val bottomInset = maxOf(sysBars.bottom, ime.bottom)
            v.updatePadding(
                left = v.paddingLeft,
                top = v.paddingTop,
                right = v.paddingRight,
                bottom = bottomInset
            )
            insets
        }
        ViewCompat.requestApplyInsets(target)
    }

    protected open fun setupUI() {}
    protected open fun setupData() {}
    protected open fun setupListener() {}

    override fun show(manager: FragmentManager, tag: String?) {
        try {
            val ft = manager.beginTransaction()
            ft.add(this, mTag)
            ft.commitAllowingStateLoss()
        } catch (e: Exception) {
            Timber.d("Show Dialog Error: $mTag : ${e.message}")
        }
    }

    fun show(manager: FragmentManager) {
        show(manager, mTag)
    }

    fun toast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    fun showHideLoading(isShow: Boolean) {
        if (activity != null && activity is BaseActivityNotRequireVM<*>) {
            if (isShow) {
                (activity as BaseActivityNotRequireVM<*>?)!!.showLoading()
            } else {
                (activity as BaseActivityNotRequireVM<*>?)!!.hiddenLoading()
            }
        }
    }
    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        binding.root.hideKeyboard()
    }
}
*/
