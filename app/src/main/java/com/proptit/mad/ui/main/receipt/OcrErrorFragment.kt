package com.proptit.mad.ui.main.receipt

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.databinding.FragmentOcrErrorBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class OcrErrorFragment : Fragment() {

    private var _binding: FragmentOcrErrorBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReceiptViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOcrErrorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.btnClose.setOnClickListener {
            viewModel.resetState()
            findNavController().navigate(R.id.action_ocrError_to_receiptScan)
        }
        binding.btnRetry.setOnClickListener {
            viewModel.resetState()
            findNavController().navigate(R.id.action_ocrError_to_receiptScan)
        }
        binding.tvManualEntry.setOnClickListener {
            viewModel.resetState()
            findNavController().navigate(R.id.action_ocrError_to_home)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
