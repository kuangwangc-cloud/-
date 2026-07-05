package com.example.ckwapp

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.example.ckwapp.data.CkwUserDbHelper
import com.example.qingyoucampus.R
import com.example.qingyoucampus.databinding.ActivityLoginCkwBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 青柚校园 · 用户登录/注册页 Activity
 */
class CkwLoginActivity : AppCompatActivity() {

    companion object {
        private const val PREFS_NAME = "ckw_login_prefs"
        private const val KEY_IS_LOGGED_IN = "is_logged_in"
        private const val KEY_USERNAME = "logged_in_username"
        private const val KEY_USER_ID = "logged_in_user_id"

        /**
         * 检查用户是否已登录
         */
        fun isLoggedIn(context: Context): Boolean {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return prefs.getBoolean(KEY_IS_LOGGED_IN, false)
        }

        /**
         * 获取当前登录用户名
         */
        fun getLoggedInUsername(context: Context): String? {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return prefs.getString(KEY_USERNAME, null)
        }

        /**
         * 获取当前登录用户ID
         */
        fun getLoggedInUserId(context: Context): Long {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return prefs.getLong(KEY_USER_ID, -1)
        }

        /**
         * 退出登录
         */
        fun logout(context: Context) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().clear().apply()
        }
    }

    private lateinit var binding: ActivityLoginCkwBinding
    private lateinit var dbHelper: CkwUserDbHelper
    private val handler = Handler(Looper.getMainLooper())

    /** 当前模式：true = 登录, false = 注册 */
    private var isLoginMode = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginCkwBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = CkwUserDbHelper.getInstance(this)

        setupListeners()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun setupListeners() {
        binding.tabLogin.setOnClickListener { switchToLoginMode() }
        binding.tabRegister.setOnClickListener { switchToRegisterMode() }
        binding.btnAction.setOnClickListener { performAction() }

        // 键盘回车键直接触发操作
        binding.etConfirmPassword.setOnEditorActionListener { _, _, _ ->
            performAction(); true
        }
    }

    private fun switchToLoginMode() {
        if (isLoginMode) return
        isLoginMode = true
        clearErrors()

        // Tab 选中态切换
        binding.tabLogin.apply {
            background = ContextCompat.getDrawable(this@CkwLoginActivity, R.drawable.bg_login_tab_active)
            setTextColor(ContextCompat.getColor(this@CkwLoginActivity, R.color.white))
        }
        binding.tabRegister.apply {
            background = ContextCompat.getDrawable(this@CkwLoginActivity, R.drawable.bg_login_tab_inactive)
            setTextColor(ContextCompat.getColor(this@CkwLoginActivity, R.color.text_secondary))
        }

        // 隐藏注册专属字段
        animateVisibility(binding.tilEmail, false)
        animateVisibility(binding.tilConfirmPassword, false)

        binding.btnAction.text = getString(R.string.login_btn_login)
        binding.tvMessage.visibility = View.GONE
        clearInputs()
    }

    private fun switchToRegisterMode() {
        if (!isLoginMode) return
        isLoginMode = false
        clearErrors()

        binding.tabRegister.apply {
            background = ContextCompat.getDrawable(this@CkwLoginActivity, R.drawable.bg_login_tab_active)
            setTextColor(ContextCompat.getColor(this@CkwLoginActivity, R.color.white))
        }
        binding.tabLogin.apply {
            background = ContextCompat.getDrawable(this@CkwLoginActivity, R.drawable.bg_login_tab_inactive)
            setTextColor(ContextCompat.getColor(this@CkwLoginActivity, R.color.text_secondary))
        }

        // 显示注册专属字段
        animateVisibility(binding.tilEmail, true)
        animateVisibility(binding.tilConfirmPassword, true)

        binding.btnAction.text = getString(R.string.login_btn_register)
        binding.tvMessage.visibility = View.GONE
        clearInputs()
    }

    /**
     * 带淡入/淡出动画切换控件可见性
     */
    private fun animateVisibility(view: View, show: Boolean) {
        if (show && view.visibility != View.VISIBLE) {
            view.alpha = 0f
            view.visibility = View.VISIBLE
            view.animate().alpha(1f).setDuration(250).start()
        } else if (!show && view.visibility == View.VISIBLE) {
            view.animate().alpha(0f).setDuration(200).withEndAction {
                view.visibility = View.GONE
            }.start()
        }
    }

    private fun performAction() {
        hideKeyboard()
        if (!validateInputs()) return

        showLoading(true)

        // 模拟短暂延迟，让 UI 更自然
        handler.postDelayed({
            if (isLoginMode) {
                doLogin()
            } else {
                doRegister()
            }
        }, 400)
    }

    private fun doLogin() {
        val username = binding.etUsername.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()

        val user = dbHelper.loginUser(username, password)

        showLoading(false)

        if (user != null) {
            saveLoginState(user.id, user.username)
            showMessage(getString(R.string.login_success, user.username), isError = false)

            handler.postDelayed({
                navigateToMain()
            }, 800)
        } else {
            showMessage(getString(R.string.login_fail), isError = true)
        }
    }

    private fun doRegister() {
        val username = binding.etUsername.text.toString().trim()
        val email = binding.etEmail.text.toString().trim().ifEmpty { null }
        val password = binding.etPassword.text.toString().trim()

        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val createdAt = dateFormat.format(Date())

        val resultId = dbHelper.registerUser(username, password, email, createdAt)

        showLoading(false)

        if (resultId > 0) {
            saveLoginState(resultId, username)
            showMessage(getString(R.string.register_success), isError = false)

            handler.postDelayed({
                navigateToMain()
            }, 1000)
        } else if (resultId == -1L) {
            showMessage(getString(R.string.register_username_exists), isError = true)
        } else {
            showMessage(getString(R.string.register_fail), isError = true)
        }
    }

    private fun validateInputs(): Boolean {
        clearErrors()
        var isValid = true

        val username = binding.etUsername.text.toString().trim()

        // 用户名校验
        when {
            username.isEmpty() -> {
                binding.tilUsername.error = getString(R.string.login_error_username_empty)
                isValid = false
            }
            username.length < 2 -> {
                binding.tilUsername.error = getString(R.string.login_error_username_short)
                isValid = false
            }
            !username.matches(Regex("^[a-zA-Z0-9_\\u4e00-\\u9fa5]+$")) -> {
                binding.tilUsername.error = getString(R.string.login_error_username_invalid)
                isValid = false
            }
        }

        // 邮箱校验（仅注册模式）
        if (!isLoginMode) {
            val email = binding.etEmail.text.toString().trim()
            if (email.isNotEmpty() && !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                binding.tilEmail.error = getString(R.string.login_error_email_invalid)
                isValid = false
            }
        }

        // 密码校验
        val password = binding.etPassword.text.toString().trim()
        when {
            password.isEmpty() -> {
                binding.tilPassword.error = getString(R.string.login_error_password_empty)
                isValid = false
            }
            password.length < 6 -> {
                binding.tilPassword.error = getString(R.string.login_error_password_short)
                isValid = false
            }
        }

        // 确认密码校验（仅注册模式）
        if (!isLoginMode) {
            val confirmPassword = binding.etConfirmPassword.text.toString().trim()
            if (confirmPassword != password) {
                binding.tilConfirmPassword.error = getString(R.string.login_error_password_mismatch)
                isValid = false
            }
        }

        return isValid
    }

    private fun clearErrors() {
        binding.tilUsername.error = null
        binding.tilEmail.error = null
        binding.tilPassword.error = null
        binding.tilConfirmPassword.error = null
        binding.tvMessage.visibility = View.GONE
    }

    private fun clearInputs() {
        binding.etUsername.text?.clear()
        binding.etEmail.text?.clear()
        binding.etPassword.text?.clear()
        binding.etConfirmPassword.text?.clear()
    }

    private fun showMessage(message: String, isError: Boolean) {
        binding.tvMessage.apply {
            text = message
            visibility = View.VISIBLE
            alpha = 0f
            animate().alpha(1f).setDuration(300).start()

            if (isError) {
                setBackgroundResource(R.drawable.bg_login_message_error)
                setTextColor(ContextCompat.getColor(this@CkwLoginActivity, R.color.error))
            } else {
                setBackgroundResource(R.drawable.bg_login_message_success)
                setTextColor(ContextCompat.getColor(this@CkwLoginActivity, R.color.primary_dark))
            }
        }
    }

    private fun showLoading(show: Boolean) {
        binding.pbLoading.isVisible = show
        binding.btnAction.isEnabled = !show
        if (show) {
            binding.btnAction.alpha = 0.6f
        } else {
            binding.btnAction.animate().alpha(1f).setDuration(200).start()
        }
    }

    private fun hideKeyboard() {
        val view = currentFocus ?: binding.root
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun saveLoginState(userId: Long, username: String) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putBoolean(KEY_IS_LOGGED_IN, true)
            putLong(KEY_USER_ID, userId)
            putString(KEY_USERNAME, username)
            apply()
        }
    }

    private fun navigateToMain() {
        if (isFinishing || isDestroyed) return
        startActivity(Intent(this, CkwMainActivity::class.java))
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }
}
