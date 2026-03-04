package com.proptit.baseapp.ultis

import android.view.View
import java.util.concurrent.atomic.AtomicBoolean

class OnSingleClickListener(
    private var millisecond: Long = 1000,
    private val clickListener: View.OnClickListener
) : View.OnClickListener {
    private var isCanClick = AtomicBoolean(true)

    override fun onClick(view: View?) {
        if (isCanClick.getAndSet(false)) {
            view?.run {
                postDelayed({ isCanClick.set(true) }, millisecond)
                clickListener.onClick(view)
            }
        }
    }
}

fun View?.setOnSingleClickListener(millisecond: Long = 1000L, onClick: () -> Unit) {
    this?.setOnClickListener(OnSingleClickListener(
        millisecond
    ) { onClick.invoke() })
}
