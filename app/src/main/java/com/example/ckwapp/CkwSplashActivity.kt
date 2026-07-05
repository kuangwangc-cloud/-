package com.example.ckwapp

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.app.AppCompatActivity
import com.example.qingyoucampus.databinding.ActivitySplashCkwBinding

/**
 * 青柚校园 · 启动页 Activity
 */
class CkwSplashActivity : AppCompatActivity() {

    companion object {
        private const val PREFS_NAME = "ckw_splash_prefs"
        private const val KEY_FIRST_LAUNCH = "is_first_launch"
        private const val DURATION_SCALE = 1500L
        private const val DURATION_GRADIENT = 2000L
        private const val SCALE_START = 0.3f
    }

    private lateinit var binding: ActivitySplashCkwBinding
    private var animatorSet: AnimatorSet? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashCkwBinding.inflate(layoutInflater)
        setContentView(binding.root)
        startSplashAnimation()
    }

    override fun onDestroy() {
        animatorSet?.cancel()
        animatorSet = null
        super.onDestroy()
    }

    private fun startSplashAnimation() {
        binding.apply {
            ivLogo.alpha = 0f
            ivLogo.scaleX = SCALE_START
            ivLogo.scaleY = SCALE_START
            tvAppName.alpha = 0f
            tvSlogan.alpha = 0f
            cardLogo.alpha = 0f
        }

        val gradientAnim = createGradientAnimation()
        val logoAnim = createLogoAnimation()
        val textAnim = createTextAnimation()

        animatorSet = AnimatorSet().apply {
            playTogether(gradientAnim, logoAnim, textAnim)
            duration = DURATION_GRADIENT
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    navigateToNext()
                }

                override fun onAnimationCancel(animation: Animator) {
                    navigateToNext()
                }
            })
            start()
        }
    }

    private fun createGradientAnimation(): ValueAnimator {
        val startColorStart = 0xFF81C784.toInt()
        val startColorEnd   = 0xFF66BB6A.toInt()
        val targetColorStart = 0xFF48BB78.toInt()
        val targetColorEnd   = 0xFF2F855A.toInt()

        return ValueAnimator.ofFloat(0f, 1f).apply {
            duration = DURATION_GRADIENT
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                val fraction = animator.animatedValue as Float
                val currentStart = evaluateColor(fraction, startColorStart, targetColorStart)
                val currentEnd   = evaluateColor(fraction, startColorEnd, targetColorEnd)
                val drawable = binding.rootSplash.background
                if (drawable is GradientDrawable) {
                    drawable.colors = intArrayOf(currentStart, currentEnd)
                }
            }
        }
    }

    private fun createLogoAnimation(): AnimatorSet {
        return AnimatorSet().run {
            playTogether(
                ObjectAnimator.ofFloat(binding.ivLogo, "scaleX", SCALE_START, 1f),
                ObjectAnimator.ofFloat(binding.ivLogo, "scaleY", SCALE_START, 1f),
                ObjectAnimator.ofFloat(binding.ivLogo, "alpha", 0f, 1f),
                ObjectAnimator.ofFloat(binding.cardLogo, "alpha", 0f, 1f)
            )
            duration = DURATION_SCALE
            interpolator = AccelerateDecelerateInterpolator()
            this
        }
    }

    private fun createTextAnimation(): AnimatorSet {
        return AnimatorSet().run {
            playTogether(
                ObjectAnimator.ofFloat(binding.tvAppName, "alpha", 0f, 1f),
                ObjectAnimator.ofFloat(binding.tvSlogan, "alpha", 0f, 1f)
            )
            duration = 1200L
            startDelay = 300L
            interpolator = DecelerateInterpolator()
            this
        }
    }

    private fun navigateToNext() {
        if (isFinishing || isDestroyed) return

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val isFirstLaunch = prefs.getBoolean(KEY_FIRST_LAUNCH, true)

        val targetActivity = when {
            CkwLoginActivity.isLoggedIn(this) -> CkwMainActivity::class.java
            isFirstLaunch -> {
                prefs.edit().putBoolean(KEY_FIRST_LAUNCH, false).apply()
                CkwIntroActivity::class.java
            }
            else -> CkwIntroActivity::class.java
        }

        startActivity(Intent(this, targetActivity))
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    private fun evaluateColor(fraction: Float, startColor: Int, endColor: Int): Int {
        val startA = (startColor shr 24) and 0xFF
        val startR = (startColor shr 16) and 0xFF
        val startG = (startColor shr 8) and 0xFF
        val startB = startColor and 0xFF

        val endA = (endColor shr 24) and 0xFF
        val endR = (endColor shr 16) and 0xFF
        val endG = (endColor shr 8) and 0xFF
        val endB = endColor and 0xFF

        val invF = 1f - fraction
        return ((startA * invF + endA * fraction).toInt() shl 24) or
               ((startR * invF + endR * fraction).toInt() shl 16) or
               ((startG * invF + endG * fraction).toInt() shl 8)  or
               ((startB * invF + endB * fraction).toInt())
    }
}
