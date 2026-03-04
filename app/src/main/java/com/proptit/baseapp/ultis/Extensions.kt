package com.proptit.baseapp.ultis

import android.app.Activity
import android.content.Context
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.proptit.baseapp.BuildConfig


fun toastDebug(msg: Any, context: Context?) {
    if (BuildConfig.DEBUG && context != null) {
        Toast.makeText(context, msg.toString(), Toast.LENGTH_SHORT).show()
    }
}

fun Fragment.toastDebug(msg: Any) {
    toastDebug(msg, context)
}

fun Activity.toastDebug(msg: Any) {
    toastDebug(msg, this)
}

fun Int?.orZero(): Int = this ?: 0
fun Long?.orZero(): Long = this ?: 0L
fun Float?.orZero(): Float = this ?: 0.0f
fun Double?.orZero(): Double = this ?: 0.0
fun <T> List<T>.toArrayList(): ArrayList<T> { return ArrayList(this) }


