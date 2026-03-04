package com.proptit.baseapp.ui.splash.welcome

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.proptit.baseapp.R
import com.proptit.baseapp.common.BaseViewModel

import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.collections.orEmpty

@HiltViewModel
class WelcomeViewModel @Inject constructor() : BaseViewModel() {
    private val _categoriesLiveData = MutableLiveData<List<Category>>(listOf())
    val categoriesLiveData = _categoriesLiveData

    fun selectCategory(position: Int) {
        val categories = _categoriesLiveData.value.orEmpty().toMutableList()
        var category = categories.getOrNull(position)
        category?.let {
            categories[position] = it.copy(isSelected = !it.isSelected)
            _categoriesLiveData.postValue(categories)
        }
    }

    fun removeAt(position: Int) {
        val currentList = _categoriesLiveData.value.orEmpty().toMutableList()
        if (position in currentList.indices) {
            currentList.removeAt(position)
            _categoriesLiveData.value = currentList
        }
    }

    fun fetchCategories() {
        viewModelScope.launch {
            val categories = listOf(
                Category("1Animal", R.drawable.galaxy),
                Category("2Anime", R.drawable.galaxy),
                Category("3Galaxy", R.drawable.galaxy),
                Category("4Illustrator Art", R.drawable.galaxy),
                Category("5Cartoon", R.drawable.galaxy),
                Category("6Food", R.drawable.galaxy),
                Category("7Festival", R.drawable.galaxy),
                Category("8Movie", R.drawable.galaxy),
                Category("9Car", R.drawable.galaxy),
                Category("10Halloween", R.drawable.galaxy),
                Category("11Love", R.drawable.galaxy),
                Category("12Christmas", R.drawable.galaxy),
                Category("13Neon", R.drawable.galaxy),
                Category("14Hero", R.drawable.galaxy),
                Category("15Animal", R.drawable.galaxy),
                Category("16Anime", R.drawable.galaxy),
                Category("17Galaxy", R.drawable.galaxy),
                Category("18Illustrator Art", R.drawable.galaxy),
                Category("19Cartoon", R.drawable.galaxy),
                Category("20Food", R.drawable.galaxy),
                Category("21Festival", R.drawable.galaxy),
                Category("22Movie", R.drawable.galaxy),
                Category("23Car", R.drawable.galaxy),
                Category("24Halloween", R.drawable.galaxy),
                Category("25Love", R.drawable.galaxy),
                Category("26Christmas", R.drawable.galaxy),
                Category("27Neon", R.drawable.galaxy),
                Category("28Hero", R.drawable.galaxy),
                Category("29Animal", R.drawable.galaxy),
                Category("30Anime", R.drawable.galaxy),

            )
            _categoriesLiveData.postValue(categories)
        }
    }
}
