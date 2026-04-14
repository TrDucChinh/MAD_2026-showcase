package com.proptit.mad.ui.main.receipt

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.yalantis.ucrop.UCrop
import com.proptit.mad.R
import com.proptit.mad.domain.model.OcrUiState
import com.proptit.mad.databinding.FragmentReceiptScanBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.File
import javax.inject.Inject

@AndroidEntryPoint
class ReceiptScanFragment : Fragment() {

    private var _binding: FragmentReceiptScanBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReceiptViewModel by activityViewModels()

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    // URI ảnh chụp từ camera
    private var cameraImageUri: Uri? = null

    // ── Launchers (phải khai báo trước onCreateView) ─────────

    /** Xin quyền CAMERA */
    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) openCamera()
        else showCameraPermissionFragment()
    }

    /** Mở camera hệ thống */
    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            cameraImageUri?.let { uri -> openCrop(uri) }
        }
    }

    /** Mở gallery */
    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { openCrop(it) }
    }

    /** UCrop result */
    private val cropLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data ?: return@registerForActivityResult
        val croppedUri = UCrop.getOutput(data)
        if (croppedUri != null) {
            startOcr(croppedUri)
            return@registerForActivityResult
        }
        val cropError = UCrop.getError(data)
        if (cropError != null) {
            showSnackbar(cropError.message ?: "Không thể chỉnh sửa ảnh")
        }
    }

    // ── Lifecycle ────────────────────────────────────────────

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentReceiptScanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupClickListeners()
        observePermissionResult()
        observeViewModel()
        applyWindowInsets()
        animateEntrance()
    }

    private fun applyWindowInsets() {
        val headerTop = binding.layoutHeader.paddingTop
        val bottomPadding = binding.layoutBottomActions.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.layoutHeader.updatePadding(top = headerTop + systemBars.top)
            binding.layoutBottomActions.updatePadding(bottom = bottomPadding + systemBars.bottom)
            insets
        }
    }

    // ── UI Setup ─────────────────────────────────────────────

    private fun setupClickListeners() {
        binding.btnBack.setOnClickListener {
            findNavController().navigateUp()
        }

        // Nút "Chụp ảnh"
        binding.btnCamera.setOnClickListener {
            val hasCameraPermission = ContextCompat.checkSelfPermission(
                requireContext(), Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED

            if (hasCameraPermission) {
                openCamera()
            } else {
                // Nhận Figma: hiện dialog riêng trước khi xin quyền
                showCameraPermissionFragment()
            }
        }

        // Nút "Chọn từ thư viện"
        binding.btnGallery.setOnClickListener {
            galleryLauncher.launch("image/*")
        }
    }

    /**
     * Navigate đến màn hình giải thích quyền camera (Figma Screen 2)
     * Thay vì show system dialog ngay, hiển thị màn hình UX-friendly trước.
     */
    private fun showCameraPermissionFragment() {
        try {
            findNavController().navigate(R.id.action_receiptScan_to_cameraPermission)
        } catch (e: Exception) {
            // Fallback: xin quyền trực tiếp từ hệ thống
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    /**
     * Entrance animation cho các button
     */
    private fun animateEntrance() {
        val slideUp = AnimationUtils.loadAnimation(requireContext(), android.R.anim.fade_in)
        binding.btnCamera.startAnimation(slideUp)
        binding.btnGallery.startAnimation(slideUp)
    }

    // ── Camera / Gallery / Crop ──────────────────────────────

    private fun openCamera() {
        val imageFile = File(
            requireContext().cacheDir,
            "receipt_${System.currentTimeMillis()}.jpg"
        )
        cameraImageUri = FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.provider",
            imageFile
        )
        cameraLauncher.launch(cameraImageUri)
    }

    /**
     * Mở UCrop để user review và chỉnh sửa ảnh trước OCR
     * (Figma Screen 4: "Chỉnh sửa ảnh")
     */
    private fun openCrop(sourceUri: Uri) {
        val destFile = File(requireContext().cacheDir, "cropped_${System.currentTimeMillis()}.jpg")
        val cropIntent = UCrop.of(sourceUri, Uri.fromFile(destFile))
            .withAspectRatio(0f, 0f)          // tự do crop
            .withMaxResultSize(1920, 1920)
            .withOptions(UCrop.Options().apply {
                setToolbarTitle("Chỉnh sửa ảnh")
                setToolbarColor(requireActivity().getColor(R.color.home_nav_active))
                setStatusBarColor(requireActivity().getColor(R.color.home_nav_active))
                setActiveControlsWidgetColor(requireActivity().getColor(R.color.home_nav_active))
                setToolbarWidgetColor(requireActivity().getColor(R.color.white))
                setHideBottomControls(true)
                setShowCropGrid(true)
                setShowCropFrame(true)
            })
            .getIntent(requireContext())
        cropLauncher.launch(cropIntent)
    }

    /**
     * Bắt đầu quét OCR → navigate sang Loading screen
     */
    private fun startOcr(imageUri: Uri) {
        val userId = firebaseAuth.currentUser?.uid ?: "test_user"
        viewModel.scanReceipt(imageUri, userId)
    }

    // ── Observe ViewModel ────────────────────────────────────

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                when (state) {
                    is OcrUiState.Idle -> {
                        setButtonsEnabled(true)
                    }
                    is OcrUiState.Scanning -> {
                        setButtonsEnabled(false)
                        // Figma Screen 3: navigate đến loading screen
                        navigateToLoading()
                    }
                    is OcrUiState.Processing -> {
                        // OcrLoadingFragment đang quan sát state riêng
                    }
                    is OcrUiState.Success -> {
                        setButtonsEnabled(true)
                        // Note: Navigation to Result is handled by OcrLoadingFragment
                    }
                    is OcrUiState.Error -> {
                        setButtonsEnabled(true)
                        showSnackbar(state.message)
                        viewModel.resetState()
                    }
                    is OcrUiState.Saved -> {
                        setButtonsEnabled(true)
                    }
                }
                }
            }
        }
    }

    private fun navigateToLoading() {
        val navController = findNavController()
        if (navController.currentDestination?.id != R.id.receiptScanFragment) {
            Timber.w("OCR_DEBUG: Bỏ qua navigateToLoading vì không còn ở ReceiptScanFragment")
            return
        }
        try {
            navController.navigate(R.id.action_receiptScan_to_ocrLoading)
        } catch (e: Exception) {
            Timber.e(e, "OCR_DEBUG: navigateToLoading thất bại")
        }
    }

    // ── Helpers ──────────────────────────────────────────────

    private fun setButtonsEnabled(enabled: Boolean) {
        binding.btnCamera.isEnabled = enabled
        binding.btnCamera.alpha = if (enabled) 1f else 0.6f
        binding.btnGallery.isEnabled = enabled
        binding.btnGallery.alpha = if (enabled) 1f else 0.6f
    }

    private fun showSnackbar(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }

    private fun observePermissionResult() {
        findNavController().currentBackStackEntry
            ?.savedStateHandle
            ?.getLiveData<Boolean>(REQUEST_OPEN_CAMERA_KEY)
            ?.observe(viewLifecycleOwner) { shouldOpen ->
                if (shouldOpen == true) {
                    findNavController().currentBackStackEntry
                        ?.savedStateHandle
                        ?.remove<Boolean>(REQUEST_OPEN_CAMERA_KEY)
                    openCamera()
                }
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val REQUEST_OPEN_CAMERA_KEY = "ocr_request_open_camera"
    }
}
