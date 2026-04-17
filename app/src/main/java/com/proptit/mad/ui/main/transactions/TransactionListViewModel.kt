package com.proptit.mad.ui.main.transactions

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.common.BaseViewModel
import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.domain.model.RecentTransaction
import com.proptit.mad.domain.repository.CategoryRepository
import com.proptit.mad.domain.repository.ReceiptDataRepository
import com.proptit.mad.domain.repository.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class TransactionListViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val walletRepository: WalletRepository,
    private val categoryRepository: CategoryRepository,
    private val receiptRepository: ReceiptDataRepository,
) : BaseViewModel() {

    private var observeTransactionsJob: Job? = null

    private val _filteredTransactions = MutableLiveData<List<RecentTransaction>>(emptyList())
    val filteredTransactions: LiveData<List<RecentTransaction>> = _filteredTransactions

    private val _categoryOptions = MutableLiveData<List<String>>(listOf(OPTION_ALL))
    val categoryOptions: LiveData<List<String>> = _categoryOptions

    private val _walletOptions = MutableLiveData<List<String>>(listOf(OPTION_ALL))
    val walletOptions: LiveData<List<String>> = _walletOptions

    private val _typeOptions = MutableLiveData(listOf(OPTION_ALL, TYPE_EXPENSE, TYPE_INCOME))
    val typeOptions: LiveData<List<String>> = _typeOptions

    private val _timeOptions = MutableLiveData(
        listOf(
            OPTION_ALL,
            TIME_TODAY,
            TIME_LAST_7_DAYS,
            TIME_THIS_MONTH,
            TIME_THIS_YEAR,
        ),
    )
    val timeOptions: LiveData<List<String>> = _timeOptions

    private val _categoriesMap = MutableLiveData<Map<String, AppCategory>>(emptyMap())
    val categoriesMap: LiveData<Map<String, AppCategory>> = _categoriesMap

    private val _deleteResult = MutableLiveData<Result<Unit>?>(null)
    val deleteResult: LiveData<Result<Unit>?> = _deleteResult

    private val allTransactions = mutableListOf<RecentTransaction>()
    private var currentFilter = TransactionFilter()

    init {
        loadCategories()
        observeTransactions()
    }

    fun updateSearchKeyword(keyword: String) {
        currentFilter = currentFilter.copy(keyword = keyword)
        applyFilter()
    }

    fun updateFilter(time: String, category: String, wallet: String, type: String) {
        currentFilter = TransactionFilter(
            keyword = currentFilter.keyword,
            time = time,
            category = category,
            wallet = wallet,
            type = type,
        )
        applyFilter()
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            runCatching {
                receiptRepository.deleteTransaction(transactionId)
            }.onSuccess {
                _deleteResult.value = Result.success(Unit)
            }.onFailure { throwable ->
                _deleteResult.value = Result.failure(throwable)
            }
        }
    }

    fun clearDeleteResult() {
        _deleteResult.value = null
    }

    private fun observeTransactions() {
        val uid = auth.currentUser?.uid ?: return
        observeTransactionsJob?.cancel()
        observeTransactionsJob = viewModelScope.launch {
            walletRepository.observeAllTransactions(uid).collectLatest { transactions ->
                allTransactions.clear()
                allTransactions.addAll(transactions)
                rebuildWalletOptions(transactions)
                applyFilter()
            }
        }
    }

    private fun loadCategories() {
        val uid = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            val categories = categoryRepository.getCategoriesForUser(uid)
            _categoriesMap.value = categories.associateBy { it.id.trim().lowercase() }
            _categoryOptions.value = listOf(OPTION_ALL) + categories.map { it.name }.distinct().sorted()
            applyFilter()
        }
    }

    private fun rebuildWalletOptions(transactions: List<RecentTransaction>) {
        val walletValues = transactions.mapNotNull { tx ->
            tx.paymentMethod.trim().takeIf { it.isNotBlank() }
        }.distinct().sorted()
        _walletOptions.value = listOf(OPTION_ALL) + walletValues
    }

    private fun applyFilter() {
        val categoriesById = _categoriesMap.value.orEmpty()
        val data = allTransactions
            .asSequence()
            .filter { currentFilter.matchTime(it) }
            .filter { currentFilter.matchType(it.type) }
            .filter { currentFilter.matchWallet(it.paymentMethod) }
            .filter { tx ->
                val categoryName = categoriesById[tx.categoryId.trim().lowercase()]?.name.orEmpty()
                currentFilter.matchCategory(categoryName)
            }
            .filter { tx ->
                val categoryName = categoriesById[tx.categoryId.trim().lowercase()]?.name.orEmpty()
                currentFilter.matchKeyword(tx, categoryName)
            }
            .toList()
        _filteredTransactions.value = data
    }

    private data class TransactionFilter(
        val keyword: String = "",
        val time: String = OPTION_ALL,
        val category: String = OPTION_ALL,
        val wallet: String = OPTION_ALL,
        val type: String = OPTION_ALL,
    ) {
        fun matchTime(tx: RecentTransaction): Boolean {
            if (time == OPTION_ALL) return true
            val txDate = parseDate(tx.date) ?: return false
            val now = Calendar.getInstance()
            return when (time) {
                TIME_TODAY -> isSameDay(txDate, now.time)
                TIME_LAST_7_DAYS -> {
                    val start = Calendar.getInstance().apply {
                        add(Calendar.DAY_OF_MONTH, -6)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    txDate >= start.time
                }
                TIME_THIS_MONTH -> {
                    val c = Calendar.getInstance().apply { time = txDate }
                    c.get(Calendar.MONTH) == now.get(Calendar.MONTH) &&
                        c.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                }
                TIME_THIS_YEAR -> {
                    val c = Calendar.getInstance().apply { time = txDate }
                    c.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                }
                else -> true
            }
        }

        fun matchCategory(categoryName: String): Boolean {
            if (category == OPTION_ALL) return true
            return normalize(categoryName) == normalize(category)
        }

        fun matchWallet(paymentMethod: String): Boolean {
            if (wallet == OPTION_ALL) return true
            return normalize(paymentMethod) == normalize(wallet)
        }

        fun matchType(txType: String): Boolean {
            if (type == OPTION_ALL) return true
            val txTypeKey = normalizeTypeKey(txType)
            val selectedTypeKey = normalizeTypeKey(type)
            return txTypeKey == selectedTypeKey
        }

        fun matchKeyword(tx: RecentTransaction, categoryName: String): Boolean {
            val q = normalize(keyword)
            if (q.isBlank()) return true
            val searchable = listOf(
                tx.note,
                tx.merchant,
                categoryName,
                tx.paymentMethod,
                tx.amount.toString(),
            ).joinToString(" ")
            return normalize(searchable).contains(q)
        }

        private fun normalize(input: String): String {
            val normalized = Normalizer.normalize(input.trim().lowercase(), Normalizer.Form.NFD)
            return normalized.replace("\\p{Mn}+".toRegex(), "")
        }

        private fun normalizeTypeKey(value: String): String {
            return when (normalize(value)) {
                "income", "thu nhap" -> "income"
                "expense", "chi tieu" -> "expense"
                else -> normalize(value)
            }
        }

        private fun parseDate(value: String): Date? {
            if (value.isBlank()) return null
            return runCatching {
                SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(value)
            }.getOrNull()
        }

        private fun isSameDay(first: Date, second: Date): Boolean {
            val d1 = Calendar.getInstance().apply { time = first }
            val d2 = Calendar.getInstance().apply { time = second }
            return d1.get(Calendar.YEAR) == d2.get(Calendar.YEAR) &&
                d1.get(Calendar.DAY_OF_YEAR) == d2.get(Calendar.DAY_OF_YEAR)
        }
    }

    companion object {
        const val OPTION_ALL = "Tất cả"
        const val TYPE_EXPENSE = "Chi tiêu"
        const val TYPE_INCOME = "Thu nhập"
        const val TIME_TODAY = "Hôm nay"
        const val TIME_LAST_7_DAYS = "7 ngày gần đây"
        const val TIME_THIS_MONTH = "Tháng này"
        const val TIME_THIS_YEAR = "Năm nay"
    }
}
