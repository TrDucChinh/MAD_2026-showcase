package com.proptit.mad.common.dialog
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.databinding.DataBindingUtil
import androidx.databinding.ViewDataBinding
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.proptit.mad.R
import timber.log.Timber

abstract class BaseDialogFragment<T : ViewDataBinding> : DialogFragment() {
    val mTag: String = this.javaClass.simpleName
    var isFullWidth = true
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
            it.setBackgroundDrawableResource(R.color.transparent)
            WindowCompat.setDecorFitsSystemWindows(it, true)
            WindowInsetsControllerCompat(it, binding.root).let { controller ->
                controller.hide(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
            if (isFullWidth) {
                val horizontalInsetPx = TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP,
                    16f,
                    resources.displayMetrics,
                ).toInt()
                val width = (resources.displayMetrics.widthPixels - (horizontalInsetPx * 2))
                    .coerceAtLeast(0)
                val height = ViewGroup.LayoutParams.WRAP_CONTENT
                it.setGravity(Gravity.CENTER)
                it.setLayout(width, height)
            }

        }
        setupData()
        setupUI()
        setupListener()
    }

    override fun onResume() {
        super.onResume()
        Timber.tag("----screen:").d(this.javaClass.simpleName)
    }

    protected abstract val layoutId: Int
    protected lateinit var binding: T

    protected open fun setupUI() {}
    protected open fun setupData() {}
    protected open fun setupListener() {}
    fun show(manager: FragmentManager) {
        if (this.isAdded) {
            return
        } else Timber.e("$mTag isAdded")
        try {
            val fragmentTransaction = manager.beginTransaction()
            fragmentTransaction.add(this, mTag)
            fragmentTransaction.commit()
        } catch (e: Exception) {
            Timber.d("Show Dialog Error: $mTag")
        }
    }
}
