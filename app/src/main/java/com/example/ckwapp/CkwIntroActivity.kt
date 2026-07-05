package com.example.ckwapp

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.example.qingyoucampus.R
import com.example.qingyoucampus.databinding.ActivityIntroCkwBinding

/**
 * 青柚校园 - 功能介绍引导页
 *
 * 功能：首次启动时展示 APP 核心功能，使用 ViewPager2 滑动浏览，
 *       最后一页提供"开始使用"按钮直接进入首页。
 */
class CkwIntroActivity : AppCompatActivity() {

    private lateinit var binding: ActivityIntroCkwBinding

    /** 功能介绍数据 */
    private val featurePages = listOf(
        FeaturePage(
            icon = R.drawable.ic_checkin,
            title = "智能打卡",
            desc = "每日作息、学习、运动打卡\n拍照记录，数据永久保存\n让你的每一天都充实有序"
        ),
        FeaturePage(
            icon = R.drawable.ic_news,
            title = "校园资讯",
            desc = "实时获取校园最新通知\n活动公告、教务信息\n不再错过任何重要消息"
        ),
        FeaturePage(
            icon = R.drawable.ic_media,
            title = "影音娱乐",
            desc = "校园广播在线收听\n网络视频随时观看\n丰富你的课余生活"
        ),
        FeaturePage(
            icon = R.drawable.ic_checkin,
            title = "数据统计",
            desc = "打卡数据可视化分析\n折线图 + 柱状图展示\n清晰了解学习与生活轨迹"
        ),
        FeaturePage(
            icon = R.drawable.ic_logo_yuzu,
            title = "即刻启程",
            desc = "青柚校园，陪你度过\n每一个闪光的大学时光\n青春打卡，不负时光！"
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityIntroCkwBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val adapter = IntroAdapter(featurePages) {
            // 最后一页点击"开始使用"
            navigateToMain()
        }

        binding.vpIntro.adapter = adapter
        binding.vpIntro.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updateIndicator(position)
                // 最后一页显示按钮，其他页隐藏
                binding.btnStart.visibility =
                    if (position == featurePages.lastIndex) View.VISIBLE else View.GONE
            }
        })

        // 初始化指示器
        setupIndicator()

        // "开始使用"按钮
        binding.btnStart.setOnClickListener { navigateToMain() }
    }

    private fun setupIndicator() {
        binding.llIndicator.removeAllViews()
        val dotSize = resources.getDimensionPixelSize(R.dimen.intro_dot_size)
        val dotMargin = resources.getDimensionPixelSize(R.dimen.intro_dot_margin)
        for (i in featurePages.indices) {
            val dot = View(this).apply {
                layoutParams = ViewGroup.MarginLayoutParams(dotSize, dotSize).apply {
                    setMargins(dotMargin, 0, dotMargin, 0)
                }
                setBackgroundResource(
                    if (i == 0) R.drawable.bg_dot_active_ckw else R.drawable.bg_dot_inactive_ckw
                )
            }
            binding.llIndicator.addView(dot)
        }
    }

    private fun updateIndicator(position: Int) {
        for (i in 0 until binding.llIndicator.childCount) {
            val dot = binding.llIndicator.getChildAt(i)
            dot.setBackgroundResource(
                if (i == position) R.drawable.bg_dot_active_ckw else R.drawable.bg_dot_inactive_ckw
            )
        }
    }

    private fun navigateToMain() {
        // 根据登录状态跳转：已登录 → 首页，未登录 → 登录页
        val target = if (CkwLoginActivity.isLoggedIn(this)) {
            CkwMainActivity::class.java
        } else {
            CkwLoginActivity::class.java
        }
        startActivity(Intent(this, target))
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    // ==================== 数据类 ====================

    data class FeaturePage(
        val icon: Int,
        val title: String,
        val desc: String
    )

    // ==================== ViewPager2 Adapter ====================

    inner class IntroAdapter(
        private val pages: List<FeaturePage>,
        private val onLastPageClick: () -> Unit
    ) : RecyclerView.Adapter<IntroAdapter.PageViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_intro_page_ckw, parent, false)
            return PageViewHolder(view)
        }

        override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
            val page = pages[position]
            holder.ivIcon.setImageResource(page.icon)
            holder.tvTitle.text = page.title
            holder.tvDesc.text = page.desc
        }

        override fun getItemCount(): Int = pages.size

        inner class PageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val ivIcon: ImageView = itemView.findViewById(R.id.iv_intro_icon)
            val tvTitle: TextView = itemView.findViewById(R.id.tv_intro_title)
            val tvDesc: TextView = itemView.findViewById(R.id.tv_intro_desc)
        }
    }
}
