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
import androidx.core.view.WindowInsetsCompat.Type.systemBars
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.campuslostfound.app.R
import com.campuslostfound.app.databinding.ActivitySplashBinding
import com.campuslostfound.app.repository.SessionRepository
import com.campuslostfound.app.ui.onboarding.OnboardingActivity
import com.campuslostfound.app.ui.auth.LoginActivity
import com.campuslostfound.app.ui.home.HomeActivity
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySplashBinding
    private lateinit var viewModel: SplashViewModel
    private var hasNavigated = false
    private val dotAnimators = mutableListOf<Animator>()
    private var progressAnimator: Animator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val factory = object : ViewModelProvider.Factory {
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return SplashViewModel(SessionRepository(applicationContext)) as T
            }
        }
        viewModel = ViewModelProvider(this, factory).get(SplashViewModel::class.java)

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
                viewModel.navigateTo.collect { destination ->
                    if (destination != null && !hasNavigated && viewModel.tryNavigate(destination)) {
                        hasNavigated = true
                        navigateTo(destination)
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
            SplashDestination.Onboarding -> Intent(this, OnboardingActivity::class.java)
            SplashDestination.Login -> Intent(this, LoginActivity::class.java)
            SplashDestination.Home -> Intent(this, HomeActivity::class.java)
        }
        startActivity(
            intent,
            ActivityOptions.makeCustomAnimation(this, R.anim.fade_in, R.anim.fade_out).toBundle()
        )
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        progressAnimator?.cancel()
        progressAnimator = null
        dotAnimators.forEach { it.cancel() }
        dotAnimators.clear()
    }
}
