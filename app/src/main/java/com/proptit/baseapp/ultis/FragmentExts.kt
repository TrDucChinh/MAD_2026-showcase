package com.proptit.baseapp.ultis

import android.os.Bundle
import androidx.annotation.IdRes
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import androidx.navigation.NavController
import androidx.navigation.NavDirections
import androidx.navigation.Navigation
import androidx.navigation.fragment.findNavController
import com.proptit.baseapp.R
import kotlinx.coroutines.launch

fun <T> Fragment.getNavigationResult(key: String = this.javaClass.simpleName) =
    findNavController().currentBackStackEntry?.savedStateHandle?.getLiveData<T>(key)

fun <T> Fragment.setNavigationResult(key: String = this.javaClass.simpleName, result: T? = null) {
    findNavController().previousBackStackEntry?.savedStateHandle?.set(key, result)
}
fun <T> Fragment.removeNavigationResult(key: String = this.javaClass.simpleName) {
    findNavController().currentBackStackEntry?.savedStateHandle?.remove<T>(key)
}

fun Fragment.findNavControllerSafely(): NavController? {
    return if (isAdded) {
        try {
            findNavController()
        } catch (e: Exception) {
            findMainNav()
        }
    } else {
        findMainNav()
    }
}

fun Fragment.findMainNav(): NavController? {
    return activity?.let {
        Navigation.findNavController(it, R.id.nav_host_fragment)
    }
}

fun Fragment.safeNavigate(direction: NavDirections, bundle: Bundle? = null) {
    with(findNavControllerSafely()) {
        this?.currentDestination?.getAction(direction.actionId)?.run {
            lifecycleScope.launch {
                withResumed {
                    if (bundle == null) {
                        navigate(direction)
                    } else {
                        navigate(direction.actionId, bundle)
                    }
                }
            }
        }
    }
}

fun Fragment.safeNavigate(@IdRes id: Int, bundle: Bundle? = null) {
    lifecycleScope.launch {
        withResumed {
            findNavControllerSafely()?.navigate(id, bundle)
        }
    }
}