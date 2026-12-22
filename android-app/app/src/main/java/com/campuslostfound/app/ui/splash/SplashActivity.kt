package com.campuslostfound.app.ui.splash

import android.animation.Animator
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.campuslostfound.app.BuildConfig
import com.campuslostfound.app.R
import com.campuslostfound.app.data.remote.AuthApi
import com.campuslostfound.app.databinding.ActivitySplashBinding
import com.campuslostfound.app.repository.AuthRepository
import com.campuslostfound.app.repository.SessionRepository
import com.campuslostfound.app.ui.admin.AdminActivity
import com.campuslostfound.app.ui.auth.LoginActivity
import com.campuslostfound.app.ui.home.HomeActivity
import com.campuslostfound.app.ui.signup.SignUpActivity
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySplashBinding
    private lateinit var viewModel: SplashViewModel
    private var hasNavigated = false
    private val dotAnimators = mutableListOf<Animator>()
    private var progressAnimator: Animator? = null
    private val authApi by lazy { AuthApi(BuildConfig.API_BASE_URL) }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val sessionRepository = SessionRepository(applicationContext)
        val authRepository = AuthRepository(authApi)
        viewModel = ViewModelProvider(this, SplashViewModel.Factory(sessionRepository, authRepository))[SplashViewModel::class.java]

        WindowCompat.setDecorFitsSystemWindows(window, false)
        applySystemBarInsets()

        if (viewModel.animationFinished.value) {
            binding.progressBar.progress = 100
        } else {
            startProgressAnimation()
        }

        startDotsAnimation()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.navigateTo.collect { destination ->
                        if (destination == null || hasNavigated) return@collect
                        if (destination == SplashDestination.Retry) {
                            if (viewModel.errorMessageRes.value == null) showRetryState()
                            return@collect
                        }
                        if (viewModel.tryNavigate(destination)) {
                            hasNavigated = true
                            navigateTo(destination)
                        }
                    }
                }
                launch {
                    viewModel.errorMessageRes.collect { messageRes ->
                        if (messageRes != null) showRetryState(messageRes)
                    }
                }
            }
        }
    }

    private fun startProgressAnimation() {
        progressAnimator = ObjectAnimator.ofInt(binding.progressBar, "progress", 0, 100)
        progressAnimator!!.duration = 3000
        progressAnimator!!.interpolator = LinearInterpolator()
        progressAnimator!!.addListener(object : Animator.AnimatorListener {
            override fun onAnimationStart(animation: Animator) {}
            override fun onAnimationEnd(animation: Animator) {
                viewModel.onProgressAnimationFinished()
            }
            override fun onAnimationCancel(animation: Animator) {}
            override fun onAnimationRepeat(animation: Animator) {}
        })
        progressAnimator!!.start()
    }

    private fun startDotsAnimation() {
        val dots = arrayOf(binding.dot1, binding.dot2, binding.dot3)
        for ((index, dot) in dots.withIndex()) {
            val animator = ObjectAnimator.ofFloat(dot, View.ALPHA, 0.3f, 1f)
            animator.duration = 600
            animator.interpolator = LinearInterpolator()
            animator.repeatCount = ValueAnimator.INFINITE
            animator.repeatMode = ValueAnimator.REVERSE
            animator.startDelay = (index * 150).toLong()
            animator.start()
            dotAnimators.add(animator)
        }
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val bottomParams = binding.bottomGroup.layoutParams as ViewGroup.MarginLayoutParams
            bottomParams.bottomMargin = dpToPx(40f) + systemBars.bottom
            binding.bottomGroup.layoutParams = bottomParams
            insets
        }
    }

    private fun dpToPx(dp: Float): Int = (dp * resources.displayMetrics.density).toInt()

    private fun navigateTo(destination: SplashDestination) {
        val intent = when (destination) {
            SplashDestination.SignUp -> Intent(this, SignUpActivity::class.java)
            SplashDestination.Home -> Intent(this, HomeActivity::class.java)
            SplashDestination.Admin -> Intent(this, AdminActivity::class.java)
            SplashDestination.Retry -> return
        }
        startActivity(
            intent,
            ActivityOptions.makeCustomAnimation(this, R.anim.fade_in, R.anim.fade_out).toBundle()
        )
        finish()
    }

    private fun showRetryState(messageRes: Int? = null) {
        val textRes = messageRes ?: viewModel.errorMessageRes.value ?: R.string.error_server_unavailable
        Snackbar.make(binding.root, getString(textRes), Snackbar.LENGTH_INDEFINITE)
            .setAction(R.string.admin_retry) { viewModel.retry() }
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        progressAnimator?.cancel()
        progressAnimator = null
        dotAnimators.forEach { it.cancel() }
        dotAnimators.clear()
        authApi.close()
    }
}
