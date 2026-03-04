package com.proptit.baseapp.common.activity

import android.content.Context
import android.os.Bundle
import androidx.annotation.LayoutRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.databinding.DataBindingUtil
import androidx.databinding.ViewDataBinding
import com.proptit.baseapp.common.BasePrefers
import com.proptit.baseapp.common.dialog.LoadingDialog
import com.proptit.baseapp.ultis.Constants
import com.proptit.baseapp.ultis.ContextUtils

import java.util.Locale

abstract class BaseActivityNotRequireVM<DB : ViewDataBinding> : AppCompatActivity() {
    private var _binding: DB? = null
    protected val binding: DB get() = _binding!!

    @get:LayoutRes
    protected abstract val layoutId: Int
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initBinding()
        setupData()
        setupUI()
        setupListener()
    }
    protected open fun initBinding() {
        _binding = createBinding()
    }

    protected open fun setupUI() {}
    protected open fun setupData() {}
    protected open fun setupListener() {}

    private fun createBinding(): DB {
        return DataBindingUtil.setContentView(this, layoutId)
    }

    override fun attachBaseContext(newBase: Context?) {
        newBase?.let { ctx ->
            val preferences = BasePrefers.initPrefs(ctx)
            val locale = preferences.locale ?: Constants.en
            locale.let {
                val locale1 = Locale.forLanguageTag(it)
                val localeUpdatedContext = ContextUtils.updateLocale(ctx, locale1)
                super.attachBaseContext(localeUpdatedContext)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemUI()
        }
    }

    private fun hideSystemUI() {
        WindowCompat.setDecorFitsSystemWindows(window, true)
        WindowInsetsControllerCompat(window, binding.root).let { windowInsetsController ->
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
            windowInsetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding?.unbind()
        _binding = null
        LoadingDialog.getInstance(this)?.destroyLoadingDialog()
    }


    fun showLoading() {
        LoadingDialog.getInstance(this)?.show()
    }

    fun hiddenLoading() {
        LoadingDialog.getInstance(this)?.hidden()
    }

}
