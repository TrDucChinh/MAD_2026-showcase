package com.proptit.baseapp.ultis

import android.net.Uri
import android.view.View
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import com.bumptech.glide.Glide
import com.daimajia.androidanimations.library.Techniques
import com.daimajia.androidanimations.library.YoYo
import java.io.File

fun ImageView?.loadImage(@RawRes @DrawableRes resId: Int?) {
    if (resId == null || this == null) return
    Glide.with(this).load(resId).into(this)
}

fun ImageView?.loadImage(uri: Uri?) {
    if (uri == null || this == null) return
    Glide.with(this).load(uri).into(this)
}

fun ImageView?.loadImage(string: String?) {
    if (string == null || this == null) return
    Glide.with(this).load(string).into(this)
}

fun ImageView?.loadImage(file: File?) {
    if (file == null || this == null) return
    Glide.with(this).load(file).into(this)
}

fun View?.gone() {
    if (this == null) return
    if (visibility != View.GONE) visibility = View.GONE
}

fun View?.visible() {
    if (this == null) return
    if (visibility != View.VISIBLE) visibility = View.VISIBLE
}

fun View?.invisible() {
    if (this == null) return
    if (visibility != View.INVISIBLE) visibility = View.INVISIBLE
}

inline fun View.hideIf(condition: () -> Boolean): View {
    if (visibility != View.INVISIBLE && condition()) {
        visibility = View.INVISIBLE
    }
    return this
}

inline fun View.goneIf(condition: () -> Boolean): View {
    if (visibility != View.GONE && condition()) {
        visibility = View.GONE
    }
    return this
}

inline fun View.hiddenIf(condition: () -> Boolean): View {
    visibility = if (condition()) {
        View.GONE
    } else {
        View.VISIBLE
    }
    return this
}

fun View.playAnimation(anim: Techniques, duration: Long? = null, loop: Boolean? = false) {
    val animationComposer = YoYo.with(anim)
    if (duration != null) animationComposer.duration(duration)
    if (loop == true) animationComposer.repeat(YoYo.INFINITE)
    this.post {
        animationComposer.playOn(this)
    }
}

fun randomAnimIn() = arrayOf(
    Techniques.BounceIn,
    Techniques.Landing,
    Techniques.BounceInDown,
    Techniques.BounceInLeft,
    Techniques.BounceInRight,
    Techniques.BounceInUp,
    Techniques.FadeIn,
    Techniques.FadeInUp,
    Techniques.FadeInDown,
    Techniques.FadeInLeft,
    Techniques.FadeInRight,
    Techniques.RotateIn,
    Techniques.RotateInDownLeft,
    Techniques.RotateInDownRight,
    Techniques.RotateInUpLeft,
    Techniques.RotateInUpRight,
    Techniques.SlideInLeft,
    Techniques.SlideInRight,
    Techniques.SlideInUp,
    Techniques.SlideInDown,
    Techniques.ZoomIn,
    Techniques.ZoomInDown,
    Techniques.ZoomInLeft,
    Techniques.ZoomInRight,
    Techniques.ZoomInUp,
).random()