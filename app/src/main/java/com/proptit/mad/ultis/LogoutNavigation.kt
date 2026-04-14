package com.proptit.mad.ultis

import androidx.fragment.app.Fragment
import androidx.navigation.NavOptions
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.R

/**
 * Đăng xuất Firebase và đưa người dùng về màn đăng nhập, xóa toàn bộ back stack trong [R.id.main_nav_graph].
 */
fun Fragment.signOutAndNavigateToLogin(firebaseAuth: FirebaseAuth) {
    firebaseAuth.signOut()
    val nav = findNavControllerSafely() ?: return
    val options = NavOptions.Builder()
        .setPopUpTo(R.id.main_nav_graph, true)
        .build()
    nav.navigate(R.id.loginFragment, null, options)
}
