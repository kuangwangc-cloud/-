package com.example.ckwapp

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.example.ckwapp.fragment.CkwCheckinFragment
import com.example.ckwapp.fragment.CkwNewsFragment
import com.example.ckwapp.fragment.CkwMediaFragment
import com.example.ckwapp.fragment.CkwMineFragment
import com.example.qingyoucampus.R
import com.example.qingyoucampus.databinding.ActivityMainCkwBinding

/**
 * 青柚校园 · 首页 Activity
 */
class CkwMainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainCkwBinding

    private var currentFragment: Fragment? = null

    private val checkinFragment by lazy { CkwCheckinFragment() }
    private val newsFragment    by lazy { CkwNewsFragment() }
    private val mediaFragment   by lazy { CkwMediaFragment() }
    private val mineFragment    by lazy { CkwMineFragment() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainCkwBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.tbMain)
        supportActionBar?.apply {
            title = getString(R.string.tab_checkin)
            setDisplayShowTitleEnabled(true)
        }

        if (savedInstanceState == null) {
            binding.bottomNav.selectedItemId = R.id.nav_checkin
            switchFragment(checkinFragment, getString(R.string.tab_checkin))
        }

        setupBottomNavigation()
        setupFab()
    }

    private fun setupBottomNavigation() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            val (fragment, title) = when (item.itemId) {
                R.id.nav_checkin -> checkinFragment to getString(R.string.tab_checkin)
                R.id.nav_news    -> newsFragment    to getString(R.string.tab_news)
                R.id.nav_media   -> mediaFragment   to getString(R.string.tab_media)
                R.id.nav_mine    -> mineFragment    to getString(R.string.tab_mine)
                else             -> return@setOnItemSelectedListener false
            }

            if (currentFragment?.javaClass == fragment.javaClass) return@setOnItemSelectedListener true

            switchFragment(fragment, title)
            true
        }

    }

    private fun switchFragment(target: Fragment, title: String) {
        val fm = supportFragmentManager
        val transaction = fm.beginTransaction()

        transaction.setCustomAnimations(
            android.R.anim.fade_in,
            android.R.anim.fade_out,
            android.R.anim.fade_in,
            android.R.anim.fade_out
        )

        currentFragment?.let { transaction.hide(it) }

        if (target.isAdded) {
            transaction.show(target)
        } else {
            transaction.add(R.id.fl_container, target)
        }

        transaction.commitAllowingStateLoss()
        currentFragment = target
        supportActionBar?.title = title
    }

    private fun setupFab() {
        binding.fabCheckin.setOnClickListener {
            binding.bottomNav.selectedItemId = R.id.nav_checkin
            binding.root.postDelayed({
                checkinFragment.showCheckinFormDialog()
            }, 300)
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_toolbar_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_intro -> {
                startActivity(Intent(this, CkwIntroActivity::class.java))
                true
            }
            R.id.action_checkin_detail -> {
                startActivity(Intent(this, CkwCheckinDetailActivity::class.java))
                true
            }
            R.id.action_about -> {
                startActivity(Intent(this, CkwAboutActivity::class.java))
                true
            }
            R.id.action_logout -> {
                showLogoutDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showLogoutDialog() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.logout_confirm_title))
            .setMessage(getString(R.string.logout_confirm_message))
            .setPositiveButton(getString(R.string.logout_confirm_yes)) { _, _ ->
                CkwLoginActivity.logout(this)
                Toast.makeText(this, getString(R.string.logout_success), Toast.LENGTH_SHORT).show()
                val intent = Intent(this, CkwLoginActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                finish()
            }
            .setNegativeButton(getString(R.string.logout_confirm_no), null)
            .show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
    }
}
