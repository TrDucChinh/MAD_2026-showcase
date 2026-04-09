package com.proptit.mad.ui.main.receipt

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.databinding.FragmentOcrSaveSuccessBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class OcrSaveSuccessFragment : Fragment() {

    private var _binding: FragmentOcrSaveSuccessBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReceiptViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOcrSaveSuccessBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnViewDetail.setOnClickListener {
            findNavController().navigate(R.id.action_ocrSaveSuccess_to_receiptDetail)
        }
        binding.btnScanMore.setOnClickListener {
            viewModel.resetState()
            viewModel.clearSavedPreview()
            findNavController().navigate(R.id.action_ocrSaveSuccess_to_receiptScan)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
