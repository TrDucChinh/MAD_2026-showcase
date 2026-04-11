package com.proptit.mad.ui.main.receipt

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.domain.model.OcrUiState
import com.proptit.mad.databinding.FragmentOcrLoadingBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import timber.log.Timber


@AndroidEntryPoint
class OcrLoadingFragment : Fragment() {

    private var _binding: FragmentOcrLoadingBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReceiptViewModel by viewModels(
        ownerProducer = { requireActivity() }
    )
    private var hasHandledTerminalState = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOcrLoadingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        observeState()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    when (state) {
                        is OcrUiState.Scanning -> {
                            binding.tvLoadingMain.text = "Đang đọc hóa đơn..."
                            binding.tvLoadingSubtitle.text = "Vui lòng đợi trong giây lát"
                            binding.tvStep.text = "Bước 1/2: Đọc văn bản từ ảnh"
                        }
                        is OcrUiState.Processing -> {
                            binding.tvLoadingMain.text = "Đang phân tích..."
                            binding.tvLoadingSubtitle.text = "Đang phân loại chi tiêu"
                            binding.tvStep.text = "Bước 2/2: Phân tích và phân loại"
                        }
                        is OcrUiState.Success -> {
                            if (hasHandledTerminalState) return@collect
                            hasHandledTerminalState = true
                            val actionId =
                                if (viewModel.shouldUseSupermarketFlow(state.result)) {
                                    R.id.action_ocrLoading_to_ocrSupermarketResult
                                } else {
                                    R.id.action_ocrLoading_to_ocrResult
                                }
                            safeNavigate(actionId)
                        }
                        is OcrUiState.Error -> {
                            if (hasHandledTerminalState) return@collect
                            hasHandledTerminalState = true
                            safeNavigate(R.id.action_ocrLoading_to_ocrError)
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    private fun safeNavigate(actionId: Int) {
        val navController = findNavController()
        val currentDestinationId = navController.currentDestination?.id
        if (currentDestinationId != R.id.ocrLoadingFragment) {
            Timber.w(
                "OCR_DEBUG: Bỏ qua navigate từ ocrLoading vì currentDestination=%s",
                currentDestinationId
            )
            return
        }

        try {
            navController.navigate(actionId)
        } catch (e: Exception) {
            Timber.e(e, "OCR_DEBUG: Navigate từ ocrLoading thất bại. actionId=%s", actionId)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
