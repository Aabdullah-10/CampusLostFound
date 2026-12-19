package com.campuslostfound.app.ui.signup

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.util.Patterns
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.campuslostfound.app.BuildConfig
import com.campuslostfound.app.R
import com.campuslostfound.app.data.remote.ApiException
import com.campuslostfound.app.data.remote.AuthApi
import com.campuslostfound.app.databinding.ActivitySignUpBinding
import com.campuslostfound.app.repository.AuthRepository
import com.campuslostfound.app.repository.SessionRepository
import com.campuslostfound.app.ui.auth.LoginActivity
import com.campuslostfound.app.ui.home.HomeActivity
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class SignUpActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySignUpBinding
    private val authApi by lazy { AuthApi(BuildConfig.API_BASE_URL) }
    private val authRepository by lazy { AuthRepository(authApi) }
    private val sessionRepository by lazy { SessionRepository(applicationContext) }
    private var isSubmitting = false
    private var passwordVisible = false
    private var profilePhotoUri: Uri? = null

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val persisted = tryPersistUriPermission(uri)
            onPhotoSelected(persisted)
        }
    }

    private val takePicturePreviewLauncher = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) {
            val uri = saveBitmapToCache(bitmap)
            if (uri != null) {
                onPhotoSelected(uri)
            } else {
                Toast.makeText(this, getString(R.string.signup_photo_error), Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySignUpBinding.inflate(layoutInflater)
        setContentView(binding.root)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        applyWindowInsets()

        restorePhoto(savedInstanceState)

        binding.ivTogglePassword.setOnClickListener { togglePasswordVisibility() }
        binding.btnRegister.setOnClickListener { submit() }
        binding.tvLoginLink.setOnClickListener {
            clearTemporaryPhotoState()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
        binding.headerTitleRow.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.mainIconContainer.setOnClickListener { showPhotoPickerDialog() }
    }

    private fun applyWindowInsets() {
        val initialLeft = binding.contentRoot.paddingLeft
        val initialTop = binding.contentRoot.paddingTop
        val initialRight = binding.contentRoot.paddingRight
        val initialBottom = binding.contentRoot.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.scrollRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            binding.contentRoot.updatePadding(
                left = initialLeft + bars.left,
                top = initialTop + bars.top,
                right = initialRight + bars.right,
                bottom = initialBottom + maxOf(bars.bottom, ime.bottom)
            )
            insets
        }
        ViewCompat.requestApplyInsets(binding.scrollRoot)
    }

    private fun showPhotoPickerDialog() {
        val options = arrayOf(
            getString(R.string.signup_photo_camera),
            getString(R.string.signup_photo_gallery)
        )
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.signup_photo_dialog_title))
            .setItems(options) { _, which ->
                when (which) {
                    0 -> launchCamera()
                    1 -> launchGallery()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun launchCamera() {
        runCatching {
            takePicturePreviewLauncher.launch(null)
        }.onFailure {
            Toast.makeText(this, getString(R.string.signup_photo_camera_unavailable), Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchGallery() {
        runCatching {
            pickImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure {
            Toast.makeText(this, getString(R.string.signup_photo_error), Toast.LENGTH_SHORT).show()
        }
    }

    private fun onPhotoSelected(uri: Uri) {
        profilePhotoUri = uri
        showProfilePhoto(uri)
    }

    private fun showProfilePhoto(uri: Uri) {
        try {
            applyPhotoToImageView(binding.ivProfilePhoto, uri, defaultPaddingDp = 10, defaultIcon = R.drawable.ic_person_outline)
            applyPhotoToImageView(binding.ivMainPhoto, uri, defaultPaddingDp = 26, defaultIcon = R.drawable.ic_person_add)
            if (binding.ivProfilePhoto.drawable == null && binding.ivMainPhoto.drawable == null) {
                resetProfilePhotoIcons()
                Toast.makeText(this, getString(R.string.signup_photo_error), Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            resetProfilePhotoIcons()
            Toast.makeText(this, getString(R.string.signup_photo_error), Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyPhotoToImageView(target: ImageView, uri: Uri, defaultPaddingDp: Int, defaultIcon: Int) {
        target.setPadding(0, 0, 0, 0)
        target.scaleType = ImageView.ScaleType.CENTER_CROP
        target.setImageURI(null)
        target.setImageURI(uri)
        if (target.drawable == null) {
            val stream = contentResolver.openInputStream(uri)
            val bitmap = stream?.use { BitmapFactory.decodeStream(it) }
            if (bitmap != null) {
                target.setImageBitmap(bitmap)
            } else {
                resetImageViewToDefault(target, defaultPaddingDp, defaultIcon)
            }
        }
    }

    private fun resetProfilePhotoIcons() {
        resetImageViewToDefault(binding.ivProfilePhoto, 10, R.drawable.ic_person_outline)
        resetImageViewToDefault(binding.ivMainPhoto, 26, R.drawable.ic_person_add)
    }

    private fun resetImageViewToDefault(target: ImageView, paddingDp: Int, iconRes: Int) {
        target.setImageResource(iconRes)
        val p = dp(paddingDp)
        target.setPadding(p, p, p, p)
        target.scaleType = ImageView.ScaleType.CENTER_INSIDE
    }

    private fun saveBitmapToCache(bitmap: Bitmap): Uri? {
        return try {
            val dir = File(cacheDir, "profile_photos").apply { mkdirs() }
            val file = File(dir, "profile_.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            Uri.fromFile(file)
        } catch (_: Exception) {
            null
        }
    }

    private fun tryPersistUriPermission(uri: Uri): Uri {
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: Exception) {
        }
        return uri
    }

    private fun restorePhoto(savedInstanceState: Bundle?) {
        val uriString = savedInstanceState?.getString(KEY_PROFILE_PHOTO_URI)
        if (!uriString.isNullOrBlank()) {
            val uri = Uri.parse(uriString)
            profilePhotoUri = uri
            showProfilePhoto(uri)
        } else {
            profilePhotoUri = null
            resetProfilePhotoIcons()
        }
    }

    private fun clearTemporaryPhotoState() {
        profilePhotoUri = null
        resetProfilePhotoIcons()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        profilePhotoUri?.let { outState.putString(KEY_PROFILE_PHOTO_URI, it.toString()) }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun togglePasswordVisibility() {
        val selection = binding.etPassword.selectionEnd
        passwordVisible = !passwordVisible
        if (passwordVisible) {
            binding.etPassword.transformationMethod = HideReturnsTransformationMethod.getInstance()
            binding.ivTogglePassword.setImageResource(R.drawable.ic_visibility)
        } else {
            binding.etPassword.transformationMethod = PasswordTransformationMethod.getInstance()
            binding.ivTogglePassword.setImageResource(R.drawable.ic_visibility_off)
        }
        binding.etPassword.setSelection(if (selection >= 0) selection else binding.etPassword.text.length)
    }

    private fun submit() {
        if (isSubmitting) return

        clearErrors()

        val fullName = binding.etFullName.text?.toString()?.trim().orEmpty()
        val email = binding.etEmail.text?.toString()?.trim().orEmpty()
        val phoneRaw = binding.etPhone.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString().orEmpty()

        var hasError = false

        if (fullName.isBlank()) {
            showFieldError(Field.FULL_NAME, getString(R.string.error_full_name_required))
            hasError = true
        } else if (fullName.length < 3 || !fullName.contains(" ")) {
            showFieldError(Field.FULL_NAME, getString(R.string.error_full_name_invalid))
            hasError = true
        }

        if (email.isBlank()) {
            showFieldError(Field.EMAIL, getString(R.string.error_email_required))
            hasError = true
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showFieldError(Field.EMAIL, getString(R.string.error_email_invalid))
            hasError = true
        }

        val normalizedPhone = normalizeEgyptianPhone(phoneRaw)
        if (phoneRaw.isBlank()) {
            showFieldError(Field.PHONE, getString(R.string.error_phone_required))
            hasError = true
        } else if (normalizedPhone == null) {
            showFieldError(Field.PHONE, getString(R.string.error_phone_invalid))
            hasError = true
        }

        if (password.isBlank()) {
            showFieldError(Field.PASSWORD, getString(R.string.error_password_required))
            hasError = true
        } else if (password.length < 8) {
            showFieldError(Field.PASSWORD, getString(R.string.error_password_short))
            hasError = true
        }

        if (hasError) return

        setLoading(true)
        lifecycleScope.launch {
            val result = authRepository.register(
                fullName = fullName,
                email = email.lowercase(),
                phoneNumber = normalizedPhone!!,
                password = password
            )
            result.onSuccess { auth ->
                val token = auth.token
                if (token.isBlank()) {
                    setLoading(false)
                    Toast.makeText(this@SignUpActivity, getString(R.string.error_generic), Toast.LENGTH_LONG).show()
                    return@onSuccess
                }
                runCatching {
                    sessionRepository.saveToken(token)
                    sessionRepository.saveUser(auth.user.fullName, auth.user.email, auth.user.phoneNumber)
                }
                    .onSuccess {
                        setLoading(false)
                        Toast.makeText(this@SignUpActivity, getString(R.string.signup_success), Toast.LENGTH_LONG).show()
                        val intent = Intent(this@SignUpActivity, HomeActivity::class.java)
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        startActivity(intent)
                    }
                    .onFailure {
                        setLoading(false)
                        Toast.makeText(this@SignUpActivity, getString(R.string.error_generic), Toast.LENGTH_LONG).show()
                    }
            }.onFailure { error ->
                setLoading(false)
                handleError(error)
            }
        }
    }

    private fun handleError(error: Throwable) {
        when (error) {
            is ApiException -> {
                when {
                    error.code == 409 && error.field == "email" -> showFieldError(Field.EMAIL, getString(R.string.error_email_exists))
                    error.code == 409 && error.field == "phoneNumber" -> showFieldError(Field.PHONE, getString(R.string.error_phone_exists))
                    error.code == 400 && error.field == "email" -> showFieldError(Field.EMAIL, error.message ?: getString(R.string.error_email_invalid))
                    error.code == 400 && error.field == "phoneNumber" -> showFieldError(Field.PHONE, error.message ?: getString(R.string.error_phone_invalid))
                    error.code == 400 && error.field == "fullName" -> showFieldError(Field.FULL_NAME, error.message ?: getString(R.string.error_full_name_invalid))
                    error.code == 400 && error.field == "password" -> showFieldError(Field.PASSWORD, error.message ?: getString(R.string.error_password_short))
                    else -> Toast.makeText(this, error.message ?: getString(R.string.error_generic), Toast.LENGTH_LONG).show()
                }
            }
            is UnknownHostException -> {
                Toast.makeText(this, getString(R.string.error_no_internet), Toast.LENGTH_LONG).show()
            }
            is SocketTimeoutException, is IOException -> {
                Toast.makeText(this, getString(R.string.error_server_unavailable), Toast.LENGTH_LONG).show()
            }
            else -> {
                Toast.makeText(this, getString(R.string.error_generic), Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun normalizeEgyptianPhone(input: String): String? {
        val digits = input.filter { it.isDigit() }
        val normalized = when {
            digits.startsWith("00201") && digits.length == 14 -> "0" + digits.substring(2)
            digits.startsWith("201") && digits.length == 12 -> "0" + digits.substring(2)
            digits.startsWith("01") && digits.length == 11 -> digits
            else -> return null
        }
        val validPrefixes = listOf("010", "011", "012", "015")
        return if (validPrefixes.any { normalized.startsWith(it) }) normalized else null
    }

    private fun setLoading(loading: Boolean) {
        isSubmitting = loading
        binding.btnRegister.isEnabled = !loading
        binding.btnRegister.alpha = if (loading) 0.7f else 1f
        binding.progressRegister.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnRegisterContent.visibility = if (loading) View.INVISIBLE else View.VISIBLE
        binding.etFullName.isEnabled = !loading
        binding.etEmail.isEnabled = !loading
        binding.etPhone.isEnabled = !loading
        binding.etPassword.isEnabled = !loading
        binding.ivTogglePassword.isEnabled = !loading
    }

    private fun clearErrors() {
        binding.tvFullNameError.visibility = View.GONE
        binding.tvEmailError.visibility = View.GONE
        binding.tvPhoneError.visibility = View.GONE
        binding.tvPasswordError.visibility = View.GONE
    }

    private fun showFieldError(field: Field, message: String) {
        when (field) {
            Field.FULL_NAME -> {
                binding.tvFullNameError.text = message
                binding.tvFullNameError.visibility = View.VISIBLE
            }
            Field.EMAIL -> {
                binding.tvEmailError.text = message
                binding.tvEmailError.visibility = View.VISIBLE
            }
            Field.PHONE -> {
                binding.tvPhoneError.text = message
                binding.tvPhoneError.visibility = View.VISIBLE
            }
            Field.PASSWORD -> {
                binding.tvPasswordError.text = message
                binding.tvPasswordError.visibility = View.VISIBLE
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            clearTemporaryPhotoState()
        }
        super.onDestroy()
        authApi.close()
    }

    private enum class Field { FULL_NAME, EMAIL, PHONE, PASSWORD }

    companion object {
        private const val KEY_PROFILE_PHOTO_URI = "profile_photo_uri"
    }
}

