package com.example.ckwapp

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.qingyoucampus.databinding.ActivityAboutCkwBinding

/**
 * 青柚校园 · 关于页面 Activity
 */
class CkwAboutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAboutCkwBinding

    private var isEntrancePlaying = false

    private var feedbackAnimator: AnimatorSet? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAboutCkwBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupClickListeners()
        binding.root.post { playEntranceAnimation() }
    }

    override fun onDestroy() {
        feedbackAnimator?.cancel()
        feedbackAnimator = null
        super.onDestroy()
    }

    // 初始化

    private fun setupToolbar() {
        binding.tbAbout.setNavigationOnClickListener {
            finish()
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        }
    }

    private fun setupClickListeners() {
        binding.cardTech.setOnClickListener {
            openUrl("https://developer.android.com")
        }

        binding.tvDevGithub.setOnClickListener {
            openUrl("https://github.com")
        }

        binding.tvDevContact.setOnClickListener {
            showContactOptions()
        }

        binding.btnFeedback.setOnClickListener { view ->
            playFeedbackAnimation(view) {
                openFeedbackChannel()
            }
        }
    }

    // 入场动画

    private fun playEntranceAnimation() {
        if (isEntrancePlaying) return
        isEntrancePlaying = true

        val cardViews = arrayOf(
            binding.cardHeader,
            binding.cardIntro,
            binding.cardTech,
            binding.cardDeveloper,
            binding.cardVersion,
            binding.btnFeedback
        )

        cardViews.forEach { view ->
            view.alpha = 0f
            view.translationY = 60f
        }

        val staggeredDelay = 80L
        cardViews.forEachIndexed { index, view ->
            view.postDelayed({
                view.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(500L)
                    .setInterpolator(AccelerateDecelerateInterpolator())
                    .withLayer()
                    .start()
            }, index * staggeredDelay)
        }
    }

    // 反馈按钮动画

    private fun playFeedbackAnimation(view: View, onEnd: () -> Unit) {
        feedbackAnimator?.cancel()

        val scaleDownX = ObjectAnimator.ofFloat(view, "scaleX", 1f, 0.96f).apply {
            duration = 100L
            interpolator = AccelerateDecelerateInterpolator()
        }
        val scaleDownY = ObjectAnimator.ofFloat(view, "scaleY", 1f, 0.96f).apply {
            duration = 100L
            interpolator = AccelerateDecelerateInterpolator()
        }

        val scaleUpX = ObjectAnimator.ofFloat(view, "scaleX", 0.96f, 1f).apply {
            duration = 350L
            interpolator = OvershootInterpolator(1.2f)
        }
        val scaleUpY = ObjectAnimator.ofFloat(view, "scaleY", 0.96f, 1f).apply {
            duration = 350L
            interpolator = OvershootInterpolator(1.2f)
        }

        feedbackAnimator = AnimatorSet().apply {
            play(scaleDownX).with(scaleDownY)
            play(scaleUpX).with(scaleUpY).after(scaleDownX)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    onEnd()
                }
            })
            start()
        }
    }

    // 业务逻辑

    private fun openUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "未找到可打开链接的应用", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showContactOptions() {
        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:qingyoucampus@example.com")
                putExtra(Intent.EXTRA_SUBJECT, "【青柚校园】意见反馈")
            }
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "未安装邮件客户端", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openFeedbackChannel() {
        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:qingyoucampus@example.com")
                putExtra(Intent.EXTRA_SUBJECT, "【青柚校园】用户反馈")
                putExtra(Intent.EXTRA_TEXT, "请在此描述您的意见或建议：\n\n\n——来自 青柚校园 v1.0.0")
            }
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            openUrl("https://github.com")
        }
    }
}
