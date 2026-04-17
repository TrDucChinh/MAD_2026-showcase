package com.proptit.mad.ui.setting

import android.net.Uri
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.bumptech.glide.Glide
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentAccountInfoBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Thông tin tài khoản (Tài khoản của tôi): avatar, tên, email, SĐT, Cập nhật, Đổi mật khẩu.
 */
@AndroidEntryPoint
class AccountInfoFragment : BaseFragmentNotRequireVM<FragmentAccountInfoBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_account_info

    @Inject
    lateinit var auth: FirebaseAuth

    @Inject
    lateinit var firestore: FirebaseFirestore

    @Inject
    lateinit var storage: FirebaseStorage

    private var pendingAvatarUri: Uri? = null

    private val pickAvatarLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            pendingAvatarUri = uri
            binding?.ivAvatar?.let { iv ->
                Glide.with(iv).load(uri).into(iv)
            }
            Toast.makeText(requireContext(), R.string.account_avatar_selected, Toast.LENGTH_SHORT).show()
        }
    }

    override fun setupUI() {
        super.setupUI()
        val user = auth.currentUser
        if (user == null) {
            Toast.makeText(requireContext(), R.string.change_pwd_error_not_signed_in, Toast.LENGTH_LONG).show()
            findNavController().popBackStack()
            return
        }
        binding?.apply {
            val name = user?.displayName?.trim().orEmpty().ifEmpty { getString(R.string.account_display_name_hint) }
            val email = user?.email.orEmpty()
            val phone = user?.phoneNumber.orEmpty()

            tvDisplayName.text = name
            tvEmailHeader.text = email.ifEmpty { getString(R.string.account_email_hint) }
            etName.setText(user?.displayName.orEmpty())
            etEmail.setText(email)
//            etPhone.setText(phone)

            val photoUrl = user.photoUrl?.toString().orEmpty()
            if (photoUrl.isNotEmpty()) {
                Glide.with(ivAvatar).load(photoUrl).into(ivAvatar)
            }
        }
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }

//            btnEditAvatar.setOnSingleClickListener {
//                pickAvatarLauncher.launch("image/*")
//            }

            btnUpdate.setOnSingleClickListener {
                val u = auth.currentUser
                if (u == null) {
                    Toast.makeText(requireContext(), R.string.change_pwd_error_not_signed_in, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                val newFullName = etName.text?.toString()?.trim().orEmpty()
//                val newPhone = etPhone.text?.toString()?.trim().orEmpty()
                if (newFullName.isEmpty()) {
                    Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                showHideLoading(true)
                val avatarUri = pendingAvatarUri
                if (avatarUri != null) {
                    uploadAvatarAndUpdateProfile(
                        user = u,
                        fullName = newFullName,
//                        phone = newPhone,
                        localUri = avatarUri,
                    )
                } else {
                    updateAuthAndFirestoreProfile(
                        user = u,
                        fullName = newFullName,
//                        phone = newPhone,
                        photoUrl = u.photoUrl?.toString().orEmpty(),
                    )
                }
            }

            rowChangePassword.setOnSingleClickListener {
                findNavController().navigate(R.id.settingsChangePasswordFragment)
            }
        }
    }

    private fun uploadAvatarAndUpdateProfile(
        user: com.google.firebase.auth.FirebaseUser,
        fullName: String,
//        phone: String,
        localUri: Uri,
    ) {
        val uid = user.uid
        val ref = storage.reference.child("users/$uid/avatar.jpg")
        ref.putFile(localUri)
            .continueWithTask { task ->
                if (!task.isSuccessful) {
                    throw task.exception ?: RuntimeException("Upload failed")
                }
                ref.downloadUrl
            }
            .addOnSuccessListener { downloadUri ->
                pendingAvatarUri = null
                updateAuthAndFirestoreProfile(
                    user = user,
                    fullName = fullName,
//                    phone = phone,
                    photoUrl = downloadUri.toString(),
                )
            }
            .addOnFailureListener { e ->
                showHideLoading(false)
                Toast.makeText(
                    requireContext(),
                    e.message ?: getString(R.string.change_pwd_error_generic),
                    Toast.LENGTH_LONG,
                ).show()
            }
    }

    private fun updateAuthAndFirestoreProfile(
        user: com.google.firebase.auth.FirebaseUser,
        fullName: String,
//        phone: String,
        photoUrl: String,
    ) {
        val request = UserProfileChangeRequest.Builder()
            .setDisplayName(fullName)
            .setPhotoUri(photoUrl.takeIf { it.isNotBlank() }?.let(Uri::parse))
            .build()

        user.updateProfile(request)
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    showHideLoading(false)
                    Toast.makeText(
                        requireContext(),
                        task.exception?.message ?: getString(R.string.change_pwd_error_generic),
                        Toast.LENGTH_LONG,
                    ).show()
                    return@addOnCompleteListener
                }

                val uid = user.uid
                val updates = hashMapOf<String, Any?>(
                    KEY_FULL_NAME to fullName,
//                    KEY_PHONE_NUMBER to phone,
                    KEY_PHOTO_URL to photoUrl,
                    KEY_UPDATED_AT to FieldValue.serverTimestamp(),
                )
                firestore.collection(COLLECTION_USERS).document(uid)
                    .set(updates, com.google.firebase.firestore.SetOptions.merge())
                    .addOnCompleteListener { fsTask ->
                        showHideLoading(false)
                        if (fsTask.isSuccessful) {
                            binding?.tvDisplayName?.text = fullName
                            Toast.makeText(requireContext(), R.string.account_update_success, Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(
                                requireContext(),
                                fsTask.exception?.message ?: getString(R.string.change_pwd_error_generic),
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
            }
    }

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val KEY_FULL_NAME = "full_name"
        private const val KEY_PHONE_NUMBER = "phone_number"
        private const val KEY_PHOTO_URL = "photo_url"
        private const val KEY_UPDATED_AT = "updated_at"
    }
}
