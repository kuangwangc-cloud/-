package com.example.ckwapp.fragment

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.example.ckwapp.data.network.CkwNewsItem
import com.example.ckwapp.data.network.CkwNewsResponse
import com.example.ckwapp.data.network.CkwRetrofitClient
import com.example.qingyoucampus.R
import com.example.qingyoucampus.databinding.FragmentNewsCkwBinding
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.PrintWriter
import java.io.StringWriter

/**
 * 青柚校园 · 资讯 Fragment
 */
class CkwNewsFragment : Fragment() {

    companion object {
        private const val TAG = "CkwNewsFragment"
    }

    private var _binding: FragmentNewsCkwBinding? = null
    private val binding get() = _binding!!

    private val newsAdapter = NewsAdapter()
    private var bannerAdapter: BannerAdapter? = null
    private val handler = Handler(Looper.getMainLooper())

    private fun log(msg: String) = Log.d(TAG, msg)
    private fun logE(msg: String, t: Throwable? = null) {
        Log.e(TAG, msg, t)
        try {
            val sw = StringWriter()
            if (t != null) t.printStackTrace(PrintWriter(sw))
            Log.e("CKW_CRASH", "NewsFragment: $msg\n${sw}")
        } catch (_: Exception) {}
    }

    private val mockNewsList: List<CkwNewsItem> = listOf(
        CkwNewsItem(id = "C001", title = "2026年春季运动会报名通知", subtitle = "各学院：2026年春季运动会将于4月18日开幕", content = "为丰富校园文化生活，增强学生体质，学校决定举办2026年春季运动会。请各学院做好报名组织工作，报名截止时间为4月10日。", type = "通知", time = "2026-04-01 10:00"),
        CkwNewsItem(id = "C002", title = "图书馆关于延长开放时间的公告", subtitle = "为服务同学们期末复习备考需求", content = "自下周一（6月16日）起，图书馆主馆开放时间调整为每日7:00-23:00，周末照常开放。考研自习室24小时开放。", type = "公告", time = "2026-06-15 15:30"),
        CkwNewsItem(id = "C003", title = "校园歌手大赛决赛精彩回顾", subtitle = "第十五届校园歌手大赛圆满落幕", content = "6月10日晚，第十五届「音你而来」校园歌手大赛决赛在体育馆举行。12名选手经过激烈角逐，最终计算机学院张同学获得冠军。", type = "活动", time = "2026-06-11 09:00"),
        CkwNewsItem(id = "C004", title = "期末考试安排及诚信考试倡议", subtitle = "教务处发布2025-2026学年第二学期期末考试安排", content = "本学期期末考试将于6月23日至7月5日进行。请同学们登录教务系统查询个人考试安排，提前做好复习准备。学校号召全体同学诚信考试。", type = "通知", time = "2026-06-10 11:00"),
        CkwNewsItem(id = "C005", title = "校园网络升级维护通知", subtitle = "6月20日0:00-6:00进行网络升级", content = "为提升校园网服务质量，信息中心计划于6月20日凌晨进行核心网络设备升级维护。期间校园网将中断约3小时。", type = "公告", time = "2026-06-14 16:20"),
        CkwNewsItem(id = "C006", title = "优秀毕业生经验分享交流会", subtitle = "多位优秀校友回校分享求职与考研经验", content = "6月12日下午，就业指导中心举办了优秀毕业生经验分享交流会。多位签约大厂、考上名校研究生的校友分享了他们的宝贵经验。", type = "活动", time = "2026-06-13 08:30"),
        CkwNewsItem(id = "C007", title = "食堂端午节特色菜品推出", subtitle = "各食堂6月20日起推出端午限定套餐", content = "为迎接端午佳节，餐饮服务中心在各食堂推出粽子、五黄等传统美食套餐，欢迎同学们前往品尝。", type = "生活", time = "2026-06-12 12:00"),
        CkwNewsItem(id = "C008", title = "2026年暑期社会实践报名开启", subtitle = "校团委组织开展暑期社会实践活动", content = "为引导广大青年学生在社会课堂中受教育、长才干、作贡献，校团委决定开展2026年暑期「三下乡」社会实践活动，即日起开始报名。", type = "通知", time = "2026-06-09 14:00"),
    )

    private val autoScrollRunnable = object : Runnable {
        override fun run() {
            if (!isAdded || _binding == null) return
            try {
                val vp = binding.vpBanner
                val count = bannerAdapter?.itemCount ?: 0
                if (count > 1) {
                    val next = (vp.currentItem + 1) % count
                    vp.setCurrentItem(next, true)
                }
            } catch (_: Exception) {}
            try { handler.postDelayed(this, 3000) } catch (_: Exception) {}
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        return try {
            log("onCreateView 开始")
            _binding = FragmentNewsCkwBinding.inflate(inflater, container, false)
            log("onCreateView inflate 成功")
            binding.root
        } catch (e: Exception) {
            logE("onCreateView 布局膨胀失败", e)
            throw e
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        try {
            log("onViewCreated 开始")
            binding.rvNews.isNestedScrollingEnabled = false
            binding.rvNews.layoutManager = LinearLayoutManager(requireContext())
            binding.rvNews.adapter = newsAdapter
            binding.srlNews.setOnRefreshListener {
                try { fetchNews() } catch (e: Exception) { logE("下拉刷新异常", e) }
            }
            log("onViewCreated 初始化完成，开始 fetchNews")
            fetchNews()
        } catch (e: Exception) {
            logE("onViewCreated 异常", e)
            throw e
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            handler.postDelayed(autoScrollRunnable, 3000)
        } catch (e: Exception) {
            logE("onResume 轮播启动异常", e)
        }
    }

    override fun onPause() {
        super.onPause()
        try { handler.removeCallbacks(autoScrollRunnable) } catch (_: Exception) {}
    }

    override fun onDestroyView() {
        super.onDestroyView()
        try { handler.removeCallbacks(autoScrollRunnable) } catch (_: Exception) {}
        _binding = null
    }

    private fun fetchNews() {
        log("fetchNews 开始")
        try {
            binding.pbLoading.visibility = View.VISIBLE
            binding.cardEmpty.visibility = View.GONE
        } catch (e: Exception) {
            logE("fetchNews 设置 loading 状态失败", e)
            return
        }

        try {
            CkwRetrofitClient.newsService.getCampusNews().enqueue(object : Callback<CkwNewsResponse> {
                override fun onResponse(call: Call<CkwNewsResponse>, response: Response<CkwNewsResponse>) {
                    if (!isAdded) {
                        log("onResponse 但 Fragment 已 detach")
                        return
                    }
                    try {
                        binding.srlNews.isRefreshing = false
                        binding.pbLoading.visibility = View.GONE

                        val body = response.body()
                        if (body?.isSuccess == true && !body.data.isNullOrEmpty()) {
                            log("API 成功，数据条数=${body.data.size}")
                            showNewsList(body.data)
                        } else {
                            log("API 返回空或无数据，使用 Mock 数据")
                            showNewsList(mockNewsList)
                        }
                    } catch (e: Exception) {
                        logE("onResponse 处理数据异常，降级 Mock", e)
                        safeShowMockData()
                    }
                }

                override fun onFailure(call: Call<CkwNewsResponse>, t: Throwable) {
                    if (!isAdded) return
                    logE("API 请求失败: ${t.message}", t)
                    try {
                        binding.srlNews.isRefreshing = false
                        binding.pbLoading.visibility = View.GONE
                        showNewsList(mockNewsList)
                    } catch (e: Exception) {
                        logE("onFailure 降级 Mock 异常", e)
                        safeShowMockData()
                    }
                }
            })
        } catch (e: Exception) {
            logE("fetchNews 网络请求异常，降级 Mock", e)
            safeShowMockData()
        }
    }

    private fun safeShowMockData() {
        try {
            if (_binding != null) {
                binding.srlNews.isRefreshing = false
                binding.pbLoading.visibility = View.GONE
                showNewsList(mockNewsList)
            }
        } catch (e: Exception) {
            logE("safeShowMockData 失败", e)
        }
    }

    private fun showNewsList(items: List<CkwNewsItem>) {
        log("showNewsList items=${items.size}")
        try {
            if (items.isEmpty()) {
                binding.rvNews.visibility = View.GONE
                binding.cardBanner.visibility = View.GONE
                binding.cardEmpty.visibility = View.VISIBLE
            } else {
                binding.rvNews.visibility = View.VISIBLE

                val bannerItems = items.take(4)
                setupBanner(bannerItems)

                val listItems = items.drop(4).ifEmpty { items }
                newsAdapter.setItems(listItems)

                binding.cardEmpty.visibility = View.GONE
            }
        } catch (e: Exception) {
            logE("showNewsList 异常", e)
        }
    }

    private fun setupBanner(items: List<CkwNewsItem>) {
        log("setupBanner items=${items.size}")
        try {
            if (items.isEmpty()) {
                binding.cardBanner.visibility = View.GONE
                return
            }

            binding.cardBanner.visibility = View.VISIBLE
            bannerAdapter = BannerAdapter(items) { item ->
                try { showNewsDetail(item) } catch (e: Exception) { logE("Banner 点击弹窗异常", e) }
            }
            binding.vpBanner.adapter = bannerAdapter
            binding.vpBanner.offscreenPageLimit = 1

            setupIndicators(items.size)

            binding.vpBanner.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    try { updateIndicators(position) } catch (_: Exception) {}
                }
            })
        } catch (e: Exception) {
            logE("setupBanner 异常", e)
        }
    }

    private fun setupIndicators(count: Int) {
        val container = binding.llBannerIndicator
        container.removeAllViews()
        for (i in 0 until count) {
            val dot = View(requireContext())
            val size = 8.dpToPx()
            val params = LinearLayout.LayoutParams(size, size).apply {
                marginStart = 4.dpToPx()
                marginEnd = 4.dpToPx()
            }
            dot.layoutParams = params
            dot.background = if (i == 0)
                android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(Color.WHITE)
                    alpha = 255
                }
            else
                android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(Color.parseColor("#66FFFFFF"))
                }
            container.addView(dot)
        }
    }

    private fun updateIndicators(position: Int) {
        val container = binding.llBannerIndicator
        for (i in 0 until container.childCount) {
            val dot = container.getChildAt(i)
            val bg = dot.background as? android.graphics.drawable.GradientDrawable
            bg?.apply {
                if (i == position) {
                    setColor(Color.WHITE); alpha = 255
                } else {
                    setColor(Color.parseColor("#66FFFFFF"))
                }
            }
        }
    }

    private fun Int.dpToPx(): Int {
        return (this * resources.displayMetrics.density).toInt()
    }

    private fun showNewsDetail(item: CkwNewsItem) {
        try {
            val ctx = requireContext()
            val scrollView = ScrollView(ctx).apply { setPadding(0, 8, 0, 0) }
            val layout = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; setPadding(24, 16, 24, 24)
            }

            layout.addView(TextView(ctx).apply {
                text = item.title ?: "无标题"; textSize = 20f; setTextColor(Color.parseColor("#1A1A1A"))
                setTypeface(null, android.graphics.Typeface.BOLD)
            })

            val metaRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL; setPadding(0, 12, 0, 0)
            }
            val tag = TextView(ctx).apply {
                text = item.type ?: "校园"; textSize = 12f
                setTextColor(Color.WHITE)
                setBackgroundColor(when (item.type) {
                    "通知" -> Color.parseColor("#FF9A3C"); "公告" -> Color.parseColor("#3182CE")
                    "活动" -> Color.parseColor("#48BB78"); "生活" -> Color.parseColor("#E53E3E")
                    else   -> Color.parseColor("#999999")
                })
                setPadding(12, 4, 12, 4)
            }
            val time = TextView(ctx).apply {
                text = "  ${item.time ?: ""}"; textSize = 12f
                setTextColor(Color.parseColor("#999999")); setPadding(12, 0, 0, 0)
            }
            metaRow.addView(tag); metaRow.addView(time); layout.addView(metaRow)

            layout.addView(View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                    setMargins(0, 16, 0, 0)
                }
                setBackgroundColor(Color.parseColor("#E8E8E8"))
            })

            if (!item.subtitle.isNullOrEmpty()) {
                layout.addView(TextView(ctx).apply {
                    text = item.subtitle; textSize = 16f; setTextColor(Color.parseColor("#666666"))
                    setTypeface(null, android.graphics.Typeface.BOLD); setPadding(0, 16, 0, 0)
                })
            }

            layout.addView(TextView(ctx).apply {
                text = item.content ?: ""; textSize = 15f; setTextColor(Color.parseColor("#1A1A1A"))
                setLineSpacing(6f, 1f); setPadding(0, if (item.subtitle.isNullOrEmpty()) 16 else 12, 0, 0)
            })

            scrollView.addView(layout)
            AlertDialog.Builder(ctx)
                .setTitle("资讯详情")
                .setView(scrollView)
                .setPositiveButton("关闭", null)
                .show()
        } catch (e: Exception) {
            logE("showNewsDetail 弹窗异常", e)
        }
    }

    private val bannerDrawables = intArrayOf(
        R.drawable.ic_news_sports,
        R.drawable.ic_news_library,
        R.drawable.ic_news_singer,
        R.drawable.ic_news_exam,
    )

    private inner class BannerAdapter(
        private val items: List<CkwNewsItem>,
        private val onClick: (CkwNewsItem) -> Unit
    ) : RecyclerView.Adapter<BannerAdapter.BannerHolder>() {

        override fun getItemCount(): Int = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BannerHolder {
            return try {
                val view = LayoutInflater.from(parent.context).inflate(R.layout.item_banner_ckw, parent, false)
                BannerHolder(view)
            } catch (e: Exception) {
                logE("BannerAdapter onCreateViewHolder 失败", e)
                throw e
            }
        }

        override fun onBindViewHolder(holder: BannerHolder, position: Int) {
            try {
                holder.bind(items[position], position)
            } catch (e: Exception) {
                logE("BannerAdapter onBindViewHolder position=$position 失败", e)
            }
        }

        inner class BannerHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val ivBanner: ImageView = itemView.findViewById(R.id.iv_banner)
            private val tvTitle: TextView = itemView.findViewById(R.id.tv_banner_title)

            fun bind(item: CkwNewsItem, pos: Int) {
                tvTitle.text = item.title ?: "校园资讯头条"
                val drawableId = bannerDrawables.getOrElse(pos % bannerDrawables.size) { R.drawable.bg_banner_campus1 }
                ivBanner.setImageResource(drawableId)
                itemView.setOnClickListener { onClick(item) }
            }
        }
    }

    private inner class NewsAdapter : RecyclerView.Adapter<NewsAdapter.ViewHolder>() {

        private val items = mutableListOf<CkwNewsItem>()

        fun setItems(newItems: List<CkwNewsItem>) {
            try {
                items.clear(); items.addAll(newItems); notifyDataSetChanged()
            } catch (e: Exception) {
                logE("NewsAdapter setItems 失败", e)
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            return try {
                val view = LayoutInflater.from(parent.context).inflate(R.layout.item_news_ckw, parent, false)
                ViewHolder(view)
            } catch (e: Exception) {
                logE("NewsAdapter onCreateViewHolder 失败", e)
                throw e
            }
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            try {
                holder.bind(items[position])
            } catch (e: Exception) {
                logE("NewsAdapter onBindViewHolder position=$position 失败", e)
            }
        }

        override fun getItemCount(): Int = items.size

        inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val tvTitle: TextView = itemView.findViewById(R.id.tv_title)
            private val tvSubtitle: TextView = itemView.findViewById(R.id.tv_subtitle)
            private val tvTime: TextView = itemView.findViewById(R.id.tv_time)
            private val tvTypeTag: TextView = itemView.findViewById(R.id.tv_type_tag)

            fun bind(item: CkwNewsItem) {
                tvTitle.text = item.title ?: "无标题"
                tvSubtitle.text = item.subtitle ?: item.content ?: ""
                tvTime.text = item.time ?: ""
                tvTypeTag.text = item.type ?: "校园"
                tvTypeTag.backgroundTintList = ColorStateList.valueOf(
                    when (item.type) {
                        "通知" -> Color.parseColor("#FF9A3C"); "公告" -> Color.parseColor("#3182CE")
                        "活动" -> Color.parseColor("#48BB78"); "生活" -> Color.parseColor("#E53E3E")
                        else   -> Color.parseColor("#999999")
                    }
                )

                itemView.setOnClickListener {
                    try { showNewsDetail(item) } catch (e: Exception) { logE("列表 item 点击弹窗异常", e) }
                }
            }
        }
    }
}
