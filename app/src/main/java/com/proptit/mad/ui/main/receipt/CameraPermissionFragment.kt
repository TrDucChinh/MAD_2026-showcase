package com.proptit.mad.ui.main.receipt

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.proptit.mad.databinding.FragmentCameraPermissionBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class CameraPermissionFragment : Fragment() {

    private var _binding: FragmentCameraPermissionBinding? = null
    private val binding get() = _binding!!

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            findNavController().previousBackStackEntry
                ?.savedStateHandle
                ?.set(ReceiptScanFragment.REQUEST_OPEN_CAMERA_KEY, true)
            findNavController().navigateUp()
        } else {
            if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
                showSnackbar("Cần cấp quyền camera để quét hóa đơn")
            } else {
                showPermissionDeniedPermanently()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCameraPermissionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupClickListeners()
    }

    private fun setupClickListeners() {
        binding.btnBack.setOnClickListener {
            findNavController().navigateUp()
        }

        binding.btnAllow.setOnClickListener {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }

        binding.btnLater.setOnClickListener {
            findNavController().navigateUp()
        }
    }

    private fun showSnackbar(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }

    private fun showPermissionDeniedPermanently() {
        Snackbar.make(binding.root, "Quyền camera đã bị từ chối vĩnh viễn", Snackbar.LENGTH_LONG)
            .setAction("Cài đặt") {
                openAppSettings()
            }
            .show()
    }

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", requireContext().packageName, null)
        }
        startActivity(intent)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
