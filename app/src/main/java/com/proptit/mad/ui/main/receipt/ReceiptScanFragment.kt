package com.proptit.mad.ui.main.receipt

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.yalantis.ucrop.UCrop
import com.proptit.mad.R
import com.proptit.mad.domain.model.OcrUiState
import com.proptit.mad.databinding.FragmentReceiptScanBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.io.File
 
@AndroidEntryPoint
class ReceiptScanFragment : Fragment() {
 
    private var _binding: FragmentReceiptScanBinding? = null
    private val binding get() = _binding!!
 
    private val viewModel: ReceiptViewModel by viewModels()
 
    // URI ảnh chụp từ camera (cần tạo trước khi mở camera)
    private var cameraImageUri: Uri? = null
 
    // ── Launchers ────────────────────────────────────────────
 
    // Launcher xin quyền camera
    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) openCamera()
        else showSnackbar("Cần quyền camera để chụp hóa đơn")
    }
 
    // Launcher mở camera
    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) cameraImageUri?.let { openCrop(it) }
    }
 
    // Launcher mở thư viện ảnh
    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { openCrop(it) }
    }
 
    // Launcher crop ảnh (uCrop)
    private val cropLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val croppedUri = UCrop.getOutput(result.data ?: return@registerForActivityResult)
        croppedUri?.let { startScan(it) }
    }
 
    // ── Lifecycle ────────────────────────────────────────────
 
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentReceiptScanBinding.inflate(inflater, container, false)
        return binding.root
    }
 
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupButtons()
        observeUiState()
    }
 
    // ── Setup UI ─────────────────────────────────────────────
 
    private fun setupButtons() {
        binding.btnCamera.setOnClickListener {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
            ) openCamera()
            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
 
        binding.btnGallery.setOnClickListener {
            galleryLauncher.launch("image/*")
        }
    }
 
    // ── Xử lý ảnh ────────────────────────────────────────────
 
    private fun openCamera() {
        // Tạo file tạm để lưu ảnh chụp
        val imageFile = File(requireContext().cacheDir, "receipt_${System.currentTimeMillis()}.jpg")
        cameraImageUri = FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.provider",
            imageFile
        )
        cameraLauncher.launch(cameraImageUri)
    }
 
    private fun openCrop(sourceUri: Uri) {
        val destUri = Uri.fromFile(
            File(requireContext().cacheDir, "cropped_${System.currentTimeMillis()}.jpg")
        )
        val cropIntent = UCrop.of(sourceUri, destUri)
            .withAspectRatio(0f, 0f)        // tự do crop
            .withMaxResultSize(1920, 1920)
            .getIntent(requireContext())
        cropLauncher.launch(cropIntent)
    }
 
    private fun startScan(imageUri: Uri) {
        // Hiển thị ảnh thumbnail
        binding.ivReceiptPreview.visibility = View.VISIBLE
        binding.ivReceiptPreview.setImageURI(imageUri)
 
        // Lấy userId từ Firebase Auth
        val userId = com.google.firebase.auth.FirebaseAuth.getInstance()
            .currentUser?.uid ?: "test_user"
 
        viewModel.scanReceipt(imageUri, userId)
    }
 
    // ── Quan sát trạng thái ──────────────────────────────────
 
    private fun observeUiState() {
        lifecycleScope.launch {
            viewModel.uiState.collect { state ->
                when (state) {
                    is OcrUiState.Idle -> {
                        binding.progressBar.visibility = View.GONE
                        binding.tvStatus.visibility = View.GONE
                    }
                    is OcrUiState.Scanning -> {
                        binding.progressBar.visibility = View.VISIBLE
                        binding.tvStatus.visibility = View.VISIBLE
                        binding.tvStatus.text = "Đang đọc hóa đơn..."
                        setButtonsEnabled(false)
                    }
                    is OcrUiState.Processing -> {
                        binding.tvStatus.text = "Đang phân tích..."
                    }
                    is OcrUiState.Success -> {
                        binding.progressBar.visibility = View.GONE
                        setButtonsEnabled(true)
 
                        // Tạm thời hiển thị snackbar vì chưa có màn hình kết quả
                        showSnackbar("Thành công: " + (state.result.merchantName ?: "Không rõ"))
                    }
                    is OcrUiState.Error -> {
                        binding.progressBar.visibility = View.GONE
                        binding.tvStatus.visibility = View.GONE
                        setButtonsEnabled(true)
                        showSnackbar(state.message)
                        viewModel.resetState()
                    }
                    is OcrUiState.Saved -> {
                        showSnackbar("✅ Đã lưu ${state.count} giao dịch!")
                        viewModel.resetState()
                    }
                }
            }
        }
    }
 
    private fun setButtonsEnabled(enabled: Boolean) {
        binding.btnCamera.isEnabled  = enabled
        binding.btnGallery.isEnabled = enabled
    }
 
    private fun showSnackbar(msg: String) {
        Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
    }
 
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

