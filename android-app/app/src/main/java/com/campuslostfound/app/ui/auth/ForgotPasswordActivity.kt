package com.campuslostfound.app.ui.auth

import android.os.Bundle
import android.util.Patterns
import android.view.View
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
import com.campuslostfound.app.databinding.ActivityForgotPasswordBinding
import com.campuslostfound.app.repository.AuthRepository
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ForgotPasswordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityForgotPasswordBinding
    private val authApi by lazy { AuthApi(BuildConfig.API_BASE_URL) }
    private val authRepository by lazy { AuthRepository(authApi) }
    private var isSubmitting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityForgotPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        applyWindowInsets()

        binding.ivBack.setOnClickListener { finish() }
        binding.tvBackToLogin.setOnClickListener { finish() }
        binding.btnSendReset.setOnClickListener { submit() }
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
        clearError()

        val email = binding.etEmail.text?.toString()?.trim().orEmpty()
        if (email.isBlank()) {
            showError(getString(R.string.error_forgot_email_required))
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError(getString(R.string.error_forgot_email_invalid))
            return
        }

        setLoading(true)
        lifecycleScope.launch {
            val result = authRepository.forgotPassword(email)
            setLoading(false)
            result.onSuccess { message ->
                Toast.makeText(
                    this@ForgotPasswordActivity,
                    message.ifBlank { getString(R.string.forgot_password_success_generic) },
                    Toast.LENGTH_LONG
                ).show()
                binding.etEmail.setText("")
            }.onFailure { error ->
                handleError(error)
            }
        }
    }

    private fun handleError(error: Throwable) {
        when (error) {
            is ApiException -> {
                if (error.code == 400 && error.field == "email") {
                    showError(error.message ?: getString(R.string.error_forgot_email_invalid))
                } else {
                    Toast.makeText(
                        this,
                        error.message ?: getString(R.string.error_generic),
                        Toast.LENGTH_LONG
                    ).show()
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

    private fun setLoading(loading: Boolean) {
        isSubmitting = loading
        binding.btnSendReset.isEnabled = !loading
        binding.btnSendReset.alpha = if (loading) 0.7f else 1f
        binding.progressSend.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnSendContent.visibility = if (loading) View.INVISIBLE else View.VISIBLE
        binding.etEmail.isEnabled = !loading
    }

    private fun clearError() {
        binding.tvEmailError.visibility = View.GONE
    }

    private fun showError(message: String) {
        binding.tvEmailError.text = message
        binding.tvEmailError.visibility = View.VISIBLE
    }

    override fun onDestroy() {
        super.onDestroy()
        authApi.close()
    }
}
