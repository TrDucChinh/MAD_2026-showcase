package com.proptit.baseapp.ui.permission


import com.bkplus.android.ui.permission.PermissionAdapter
import com.harison.core.app.ui.main.ui.permission.Permission
import com.proptit.baseapp.R
import com.proptit.baseapp.common.fragment.BaseFragmentNotRequireVM
import com.proptit.baseapp.databinding.FragmentPermissionsBinding


class PermissionFragment : BaseFragmentNotRequireVM<FragmentPermissionsBinding>() {
    override val layoutId: Int
        get() = R.layout.fragment_permissions

    private val listPermissions = arrayListOf<Permission>()
    private lateinit var adapter: PermissionAdapter
}