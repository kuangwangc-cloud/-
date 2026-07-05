package com.example.ckwapp.fragment

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.example.ckwapp.CkwLoginActivity
import com.example.ckwapp.data.CkwDbHelper
import com.example.ckwapp.data.CkwUserDbHelper
import com.example.qingyoucampus.R
import com.example.qingyoucampus.databinding.FragmentMineCkwBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 青柚校园 · 我的 Fragment
 */
class CkwMineFragment : Fragment() {

    private var _binding: FragmentMineCkwBinding? = null
    private val binding get() = _binding!!

    private val dbHelper by lazy { CkwDbHelper.getInstance(requireContext()) }
    private val userDbHelper by lazy { CkwUserDbHelper.getInstance(requireContext()) }

    private val currentUsername: String
        get() = CkwLoginActivity.getLoggedInUsername(requireContext()) ?: ""

    private val currentUserId: Long
        get() = CkwLoginActivity.getLoggedInUserId(requireContext())

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMineCkwBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadUserInfo()
        loadCheckinStats()
        setupLogoutButton()
    }

    override fun onResume() {
        super.onResume()
        loadCheckinStats()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun loadUserInfo() {
        val username = currentUsername
        if (username.isEmpty()) return

        val firstChar = if (username.isNotEmpty()) username.take(1) else "?"
        binding.tvAvatarLetter.text = firstChar

        binding.tvUsername.text = username

        val userById = if (currentUserId > 0) userDbHelper.queryUserById(currentUserId) else null

        if (userById != null) {
            binding.tvUserId.text = userById.id.toString()
            binding.tvEmail.text = userById.email ?: "未设置"
            binding.tvCreatedAt.text = userById.createdAt
        } else {
            binding.tvUserId.text = currentUserId.coerceAtLeast(0).toString()
            binding.tvEmail.text = "未设置"
            binding.tvCreatedAt.text = "--"
        }
    }

    private fun loadCheckinStats() {
        val username = currentUsername
        if (username.isEmpty()) return

        val allRecords = dbHelper.queryAllCheckins(username)
            .filter { it.isComplete == 1 }

        binding.tvCheckinTotal.text = allRecords.size.toString()

        val monthPrefix = SimpleDateFormat("yyyy-MM", Locale.getDefault())
            .format(Calendar.getInstance().time)
        val monthCount = allRecords.count { it.time?.startsWith(monthPrefix) == true }
        binding.tvCheckinMonth.text = monthCount.toString()

        val streak = calculateStreak(allRecords)
        binding.tvCheckinStreak.text = streak.toString()
    }

    private fun calculateStreak(records: List<CkwDbHelper.CheckinRecord>): Int {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val calendar = Calendar.getInstance()

        val checkedDates = records.mapNotNull { record ->
            record.time?.let { time ->
                if (time.length >= 10) time.substring(0, 10) else null
            }
        }.toSet()

        var streak = 0
        while (true) {
            val dateStr = dateFormat.format(calendar.time)
            if (dateStr !in checkedDates) break
            streak++
            calendar.add(Calendar.DAY_OF_YEAR, -1)
            if (streak >= 365) break
        }
        return streak
    }

    private fun setupLogoutButton() {
        binding.btnLogout.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.logout_confirm_title))
                .setMessage(getString(R.string.logout_confirm_message))
                .setPositiveButton(getString(R.string.logout_confirm_yes)) { _, _ ->
                    CkwLoginActivity.logout(requireContext())
                    Toast.makeText(requireContext(),
                        getString(R.string.logout_success), Toast.LENGTH_SHORT).show()
                    val intent = Intent(requireContext(), CkwLoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                    requireActivity().overridePendingTransition(
                        android.R.anim.fade_in, android.R.anim.fade_out)
                    requireActivity().finish()
                }
                .setNegativeButton(getString(R.string.logout_confirm_no), null)
                .show()
        }
    }
}
