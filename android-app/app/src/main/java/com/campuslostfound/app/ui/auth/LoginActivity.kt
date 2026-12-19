package com.campuslostfound.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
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
import com.campuslostfound.app.databinding.ActivityLoginBinding
import com.campuslostfound.app.repository.AuthRepository
import com.campuslostfound.app.repository.SessionRepository
import com.campuslostfound.app.ui.home.HomeActivity
import com.campuslostfound.app.ui.signup.SignUpActivity
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val authApi by lazy { AuthApi(BuildConfig.API_BASE_URL) }
    private val authRepository by lazy { AuthRepository(authApi) }
    private val sessionRepository by lazy { SessionRepository(applicationContext) }
    private var passwordVisible = false
    private var isSubmitting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        applyWindowInsets()

        binding.ivTogglePassword.setOnClickListener { togglePasswordVisibility() }
        binding.btnLogin.setOnClickListener { submit() }
        binding.tvGoToSignUp.setOnClickListener { navigateToSignUp() }
        binding.ivBack.setOnClickListener { navigateToSignUp() }
        binding.tvForgotPassword.setOnClickListener {
            startActivity(Intent(this, ForgotPasswordActivity::class.java))
        }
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

    private fun navigateToSignUp() {
        val intent = Intent(this, SignUpActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        startActivity(intent)
        finish()
    }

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

        val identifier = binding.etIdentifier.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString().orEmpty()

        var hasError = false
        if (identifier.isBlank()) {
            showIdentifierError(getString(R.string.error_login_identifier_required))
            hasError = true
        } else if (!isValidIdentifier(identifier)) {
            showIdentifierError(getString(R.string.error_login_identifier_invalid))
            hasError = true
        }

        if (password.isBlank()) {
            showPasswordError(getString(R.string.error_login_password_required))
            hasError = true
        }

        if (hasError) return

        setLoading(true)
        lifecycleScope.launch {
            val result = authRepository.login(identifier = identifier, password = password)
            result.onSuccess { auth ->
                val token = auth.token
                if (token.isBlank()) {
                    setLoading(false)
                    Toast.makeText(this@LoginActivity, getString(R.string.error_generic), Toast.LENGTH_LONG).show()
                    return@onSuccess
                }
                runCatching {
                    sessionRepository.saveToken(token)
                    sessionRepository.saveUser(auth.user.fullName, auth.user.email, auth.user.phoneNumber)
                }
                    .onSuccess {
                        setLoading(false)
                        val intent = Intent(this@LoginActivity, HomeActivity::class.java)
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        startActivity(intent)
                    }
                    .onFailure {
                        setLoading(false)
                        Toast.makeText(this@LoginActivity, getString(R.string.error_generic), Toast.LENGTH_LONG).show()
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
                    error.code == 400 && error.field == "identifier" -> showIdentifierError(
                        error.message ?: getString(R.string.error_login_identifier_invalid)
                    )
                    error.code == 400 && error.field == "password" -> showPasswordError(
                        error.message ?: getString(R.string.error_login_password_required)
                    )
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

    private fun isValidIdentifier(value: String): Boolean {
        if (Patterns.EMAIL_ADDRESS.matcher(value).matches()) return true
        val digits = value.filter { it.isDigit() }
        val normalized = when {
            digits.startsWith("00201") && digits.length == 14 -> "0" + digits.substring(2)
            digits.startsWith("201") && digits.length == 12 -> "0" + digits.substring(2)
            digits.startsWith("01") && digits.length == 11 -> digits
            else -> null
        } ?: return false
        return listOf("010", "011", "012", "015").any { normalized.startsWith(it) }
    }

    private fun setLoading(loading: Boolean) {
        isSubmitting = loading
        binding.btnLogin.isEnabled = !loading
        binding.btnLogin.alpha = if (loading) 0.7f else 1f
        binding.progressLogin.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnLoginContent.visibility = if (loading) View.INVISIBLE else View.VISIBLE
        binding.etIdentifier.isEnabled = !loading
        binding.etPassword.isEnabled = !loading
        binding.ivTogglePassword.isEnabled = !loading
        binding.cbRememberDevice.isEnabled = !loading
    }

    private fun clearErrors() {
        binding.tvIdentifierError.visibility = View.GONE
        binding.tvPasswordError.visibility = View.GONE
    }

    private fun showIdentifierError(message: String) {
        binding.tvIdentifierError.text = message
        binding.tvIdentifierError.visibility = View.VISIBLE
    }

    private fun showPasswordError(message: String) {
        binding.tvPasswordError.text = message
        binding.tvPasswordError.visibility = View.VISIBLE
    }

    override fun onDestroy() {
        super.onDestroy()
        authApi.close()
    }
}
