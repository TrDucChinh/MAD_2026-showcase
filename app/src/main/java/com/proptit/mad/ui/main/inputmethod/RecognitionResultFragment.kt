package com.proptit.mad.ui.main.inputmethod

import android.app.DatePickerDialog
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragment
import com.proptit.mad.databinding.FragmentRecognitionResultBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@AndroidEntryPoint
class RecognitionResultFragment : BaseFragment<FragmentRecognitionResultBinding, RecognitionResultViewModel>() {

    override val layoutId: Int
        get() = R.layout.fragment_recognition_result

    override val viewModel: RecognitionResultViewModel by viewModels()

    override fun setupData() {
        super.setupData()

        val recognizedText = arguments?.getString(ARG_RECOGNIZED_TEXT).orEmpty()
        viewModel.bindRecognizedText(recognizedText)

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            binding?.apply {
                tvRecognizedQuote.text = if (state.recognizedText.isNotBlank()) {
                    getString(R.string.recognition_result_quote_template, state.recognizedText)
                } else {
                    getString(R.string.recognition_result_quote_template, getString(R.string.ai_processing_preview_default))
                }
                etAmount.setText(state.amount)
                etCategory.setText(state.category, false)
                etDate.setText(state.date)
                etNote.setText(state.note)
            }
        }

        setupCategoryDropdown()
        setupKeyboardAwareScroll()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener {
                findNavController().popBackStack()
            }
            btnCancel.setOnSingleClickListener {
                findNavController().popBackStack(R.id.inputMethodFragment, false)
            }
            btnSave.setOnSingleClickListener {
                findNavController().navigate(R.id.expendFragment)
            }

            etDate.setOnSingleClickListener { showDatePicker() }
            ivDatePicker.setOnSingleClickListener { showDatePicker() }

            ivCategoryDropdown.setOnSingleClickListener {
                etCategory.showDropDown()
            }
        }
    }

    private fun setupCategoryDropdown() {
        val context = context ?: return
        val dropdownAdapter = ArrayAdapter(
            context,
            android.R.layout.simple_dropdown_item_1line,
            resources.getStringArray(R.array.recognition_result_categories),
        )

        binding?.etCategory?.apply {
            threshold = 0
            setAdapter(dropdownAdapter)
            setOnClickListener { showDropDown() }
            setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) showDropDown()
            }
        }
    }

    private fun showDatePicker() {
        val context = context ?: return
        val format = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val calendar = Calendar.getInstance()

        val currentText = binding?.etDate?.text?.toString().orEmpty()
        runCatching { format.parse(currentText) }
            .getOrNull()
            ?.let { calendar.time = it }

        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                binding?.etDate?.setText(
                    String.format(Locale.getDefault(), "%02d/%02d/%04d", dayOfMonth, month + 1, year),
                )
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH),
        ).show()
    }

    private fun setupKeyboardAwareScroll() {
        val rootView = binding?.root ?: return

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            binding?.contentScroll?.setPadding(
                0,
                0,
                0,
                imeBottom + 16.dp(),
            )
            insets
        }

        listOf(binding?.etAmount, binding?.etNote).forEach { field ->
            field?.setOnFocusChangeListener { view, hasFocus ->
                if (hasFocus) {
                    scrollFieldAboveKeyboard(view)
                }
            }
        }

        ViewCompat.requestApplyInsets(rootView)
    }

    private fun scrollFieldAboveKeyboard(view: View) {
        val scrollView = binding?.contentScroll ?: return
        val scrollContent = scrollView.getChildAt(0) as? View ?: return

        scrollView.post {
            val targetTop = view.topRelativeTo(scrollContent)
            scrollView.smoothScrollTo(0, (targetTop - 28.dp()).coerceAtLeast(0))
        }
    }

    private fun View.topRelativeTo(parent: View): Int {
        var current: View? = this
        var totalTop = 0
        while (current != null && current !== parent) {
            totalTop += current.top
            current = current.parent as? View
        }
        return totalTop
    }

    private fun Int.dp(): Int = (this * resources.displayMetrics.density).toInt()

    companion object {
        const val ARG_RECOGNIZED_TEXT = "recognizedText"
    }
}


