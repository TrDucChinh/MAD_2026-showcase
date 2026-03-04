package com.proptit.baseapp.ui.main.home


import com.proptit.baseapp.api.ApiService
import com.proptit.baseapp.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val apiService: ApiService,
) : BaseViewModel() {

}
