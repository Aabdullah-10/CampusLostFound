package com.campuslostfound.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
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
import com.campuslostfound.app.databinding.ActivityResetPasswordBinding
import com.campuslostfound.app.repository.AuthRepository
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ResetPasswordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityResetPasswordBinding
    private val authApi by lazy { AuthApi(BuildConfig.API_BASE_URL) }
    private val authRepository by lazy { AuthRepository(authApi) }
    private var isSubmitting = false
    private var newPasswordVisible = false
    private var confirmPasswordVisible = false
    private var resetToken: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityResetPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        applyWindowInsets()

        resetToken = readTokenFromIntent(intent).orEmpty()
        if (resetToken.isBlank()) {
            showTokenError(getString(R.string.reset_password_missing_token))
            setFormEnabled(false)
        }

        binding.ivBack.setOnClickListener { navigateToLogin(clearTask = false) }
        binding.tvBackToLogin.setOnClickListener { navigateToLogin(clearTask = false) }
        binding.ivToggleNewPassword.setOnClickListener {
            newPasswordVisible = togglePassword(binding.etNewPassword, binding.ivToggleNewPassword, newPasswordVisible)
        }
        binding.ivToggleConfirmPassword.setOnClickListener {
            confirmPasswordVisible = togglePassword(binding.etConfirmPassword, binding.ivToggleConfirmPassword, confirmPasswordVisible)
        }
        binding.btnResetPassword.setOnClickListener { submit() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val token = readTokenFromIntent(intent)
        if (!token.isNullOrBlank()) {
            resetToken = token
            clearErrors()
            setFormEnabled(true)
        }
    }

    private fun readTokenFromIntent(intent: Intent?): String? {
        val data = intent?.data ?: return null
        // Only accept token from our reset path.
        val path = data.path.orEmpty()
        if (!path.startsWith("/reset-password")) return null
        return data.getQueryParameter("token")?.trim()?.takeIf { it.isNotBlank() }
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

    private fun submit() {
        if (isSubmitting) return
        clearErrors()

        val token = resetToken.trim()
        if (token.isBlank()) {
            showTokenError(getString(R.string.reset_password_missing_token))
            return
        }

        val newPassword = binding.etNewPassword.text?.toString().orEmpty()
        val confirmPassword = binding.etConfirmPassword.text?.toString().orEmpty()
        var hasError = false

        if (newPassword.isBlank()) {
            showNewPasswordError(getString(R.string.error_reset_password_required)); hasError = true
        } else if (newPassword.length < 8) {
            showNewPasswordError(getString(R.string.error_reset_password_short)); hasError = true
        }

        if (confirmPassword.isBlank()) {
            showConfirmPasswordError(getString(R.string.error_reset_confirm_required)); hasError = true
        } else if (newPassword != confirmPassword) {
            showConfirmPasswordError(getString(R.string.error_reset_password_mismatch)); hasError = true
        }

        if (hasError) return

        setLoading(true)
        lifecycleScope.launch {
            val result = authRepository.resetPassword(token, newPassword, confirmPassword)
            setLoading(false)
            result.onSuccess { message ->
                Toast.makeText(
                    this@ResetPasswordActivity,
                    message.ifBlank { getString(R.string.reset_password_success) },
                    Toast.LENGTH_LONG
                ).show()
                navigateToLogin(clearTask = true)
            }.onFailure { error ->
                handleError(error)
            }
        }
    }

    private fun handleError(error: Throwable) {
        when (error) {
            is ApiException -> {
                when {
                    error.field == "newPassword" -> showNewPasswordError(error.message ?: getString(R.string.error_reset_password_short))
                    error.field == "confirmPassword" -> showConfirmPasswordError(error.message ?: getString(R.string.error_reset_password_mismatch))
                    error.field == "token" || error.code == 400 -> showTokenError(error.message ?: getString(R.string.reset_password_invalid_link))
                    else -> Toast.makeText(this, error.message ?: getString(R.string.error_generic), Toast.LENGTH_LONG).show()
                }
            }
            is UnknownHostException -> Toast.makeText(this, getString(R.string.error_no_internet), Toast.LENGTH_LONG).show()
            is SocketTimeoutException, is IOException -> Toast.makeText(this, getString(R.string.error_server_unavailable), Toast.LENGTH_LONG).show()
            else -> Toast.makeText(this, getString(R.string.error_generic), Toast.LENGTH_LONG).show()
        }
    }

    private fun togglePassword(editText: EditText, icon: ImageView, visible: Boolean): Boolean {
        val selection = editText.selectionEnd
        val next = !visible
        if (next) {
            editText.transformationMethod = HideReturnsTransformationMethod.getInstance()
            icon.setImageResource(R.drawable.ic_visibility)
        } else {
            editText.transformationMethod = PasswordTransformationMethod.getInstance()
            icon.setImageResource(R.drawable.ic_visibility_off)
        }
        editText.setSelection(if (selection >= 0) selection else editText.text.length)
        return next
    }

    private fun setLoading(loading: Boolean) {
        isSubmitting = loading
        binding.btnResetPassword.isEnabled = !loading
        binding.btnResetPassword.alpha = if (loading) 0.7f else 1f
        binding.progressReset.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnResetContent.visibility = if (loading) View.INVISIBLE else View.VISIBLE
        setFormEnabled(!loading)
    }

    private fun setFormEnabled(enabled: Boolean) {
        binding.etNewPassword.isEnabled = enabled && resetToken.isNotBlank()
        binding.etConfirmPassword.isEnabled = enabled && resetToken.isNotBlank()
        binding.ivToggleNewPassword.isEnabled = enabled && resetToken.isNotBlank()
        binding.ivToggleConfirmPassword.isEnabled = enabled && resetToken.isNotBlank()
        binding.btnResetPassword.isEnabled = enabled && resetToken.isNotBlank()
        binding.btnResetPassword.alpha = if (binding.btnResetPassword.isEnabled) 1f else 0.7f
    }

    private fun clearErrors() {
        binding.tvNewPasswordError.visibility = View.GONE
        binding.tvConfirmPasswordError.visibility = View.GONE
        binding.tvTokenError.visibility = View.GONE
    }

    private fun showNewPasswordError(message: String) {
        binding.tvNewPasswordError.text = message
        binding.tvNewPasswordError.visibility = View.VISIBLE
    }

    private fun showConfirmPasswordError(message: String) {
        binding.tvConfirmPasswordError.text = message
        binding.tvConfirmPasswordError.visibility = View.VISIBLE
    }

    private fun showTokenError(message: String) {
        binding.tvTokenError.text = message
        binding.tvTokenError.visibility = View.VISIBLE
    }

    private fun navigateToLogin(clearTask: Boolean) {
        val intent = Intent(this, LoginActivity::class.java)
        if (clearTask) {
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        } else {
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        authApi.close()
    }
}
