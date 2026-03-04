package com.proptit.mad.ui.main.home


import com.proptit.mad.api.ApiService
import com.proptit.mad.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val apiService: ApiService,
) : BaseViewModel() {

}
