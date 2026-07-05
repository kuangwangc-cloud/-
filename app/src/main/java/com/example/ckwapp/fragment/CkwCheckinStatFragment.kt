package com.example.ckwapp.fragment

import android.animation.ValueAnimator
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.*
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.ckwapp.CkwLoginActivity
import com.example.ckwapp.data.CkwDbHelper
import com.example.ckwapp.data.CkwDbHelper.CheckinRecord
import com.example.qingyoucampus.R
import com.example.qingyoucampus.databinding.FragmentCheckinStatCkwBinding
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.interfaces.datasets.IBarDataSet
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet
import com.google.android.material.snackbar.Snackbar
import java.text.SimpleDateFormat
import java.util.*

/**
 * 青柚校园 · 打卡数据统计 Fragment
 */
class CkwCheckinStatFragment : androidx.fragment.app.Fragment() {

    private var _binding: FragmentCheckinStatCkwBinding? = null
    private val binding get() = _binding!!

    private val dbHelper by lazy { CkwDbHelper.getInstance(requireContext()) }

    private val currentUsername: String
        get() = CkwLoginActivity.getLoggedInUsername(requireContext()) ?: ""

    private lateinit var historyAdapter: CheckinHistoryAdapter

    private var currentPeriod = 0

    private var isChartAnimating = false

    private val colorPrimary = Color.parseColor("#48BB78")
    private val colorPrimaryFill = Color.parseColor("#3348BB78")
    private val colorSecondary = Color.parseColor("#FF9A3C")
    private val colorStudy = Color.parseColor("#3182CE")
    private val colorSport = Color.parseColor("#FF9A3C")
    private val colorRoutine = Color.parseColor("#48BB78")
    private val colorTextSecondary = Color.parseColor("#666666")
    private val colorTextTertiary = Color.parseColor("#999999")
    private val colorAxisLine = Color.parseColor("#E8E8E8")

    private val dateFullSdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val dateDisplaySdf = SimpleDateFormat("M/dd", Locale.getDefault())

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCheckinStatCkwBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupSpinner()
        setupChartBaseStyle()
        loadAllData()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        isChartAnimating = false
        _binding = null
    }

    private fun setupSpinner() {
        binding.spPeriod.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                if (pos == currentPeriod) return
                currentPeriod = pos
                loadAllData()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun setupChartBaseStyle() {
        configureLineChart(binding.lcTrend)
        configureBarChart(binding.bcType)
    }

    private fun configureLineChart(chart: LineChart) {
        chart.apply {
            description.isEnabled = false
            setTouchEnabled(true)
            isDragEnabled = true
            setScaleEnabled(false)
            setPinchZoom(false)
            setDrawGridBackground(false)
            setExtraOffsets(12f, 12f, 12f, 12f)
            setNoDataText("加载中…")
            setNoDataTextColor(colorTextTertiary)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                setDrawAxisLine(true)
                axisLineColor = colorAxisLine
                textSize = 11f
                textColor = colorTextTertiary
                granularity = 1f
                setAvoidFirstLastClipping(true)
            }

            axisLeft.apply {
                setDrawGridLines(false)
                setDrawAxisLine(false)
                textSize = 11f
                textColor = colorTextTertiary
                axisMinimum = 0f
                granularity = 1f
            }

            axisRight.isEnabled = false

            legend.apply {
                textSize = 12f
                textColor = colorTextSecondary
                verticalAlignment =
                    com.github.mikephil.charting.components.Legend.LegendVerticalAlignment.TOP
                horizontalAlignment =
                    com.github.mikephil.charting.components.Legend.LegendHorizontalAlignment.RIGHT
                orientation =
                    com.github.mikephil.charting.components.Legend.LegendOrientation.HORIZONTAL
                setDrawInside(false)
            }
        }
    }

    private fun configureBarChart(chart: BarChart) {
        chart.apply {
            description.isEnabled = false
            setTouchEnabled(true)
            isDragEnabled = false
            setScaleEnabled(false)
            setPinchZoom(false)
            setDrawGridBackground(false)
            setExtraOffsets(12f, 12f, 12f, 12f)
            setNoDataText("加载中…")
            setNoDataTextColor(colorTextTertiary)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                setDrawAxisLine(true)
                axisLineColor = colorAxisLine
                textSize = 11f
                textColor = colorTextTertiary
                granularity = 1f
                setAvoidFirstLastClipping(true)
            }

            axisLeft.apply {
                setDrawGridLines(false)
                setDrawAxisLine(false)
                textSize = 11f
                textColor = colorTextTertiary
                axisMinimum = 0f
                granularity = 1f
            }

            axisRight.isEnabled = false
            legend.isEnabled = false
        }
    }

    private fun loadAllData() {
        toggleLoading(true)

        binding.root.post {
            try {
                val allRecords = dbHelper.queryAllCheckins(currentUsername)
                val records = filterByPeriod(allRecords)

                refreshLineChart(records)
                refreshBarChart(records)

                historyAdapter.setItems(records)

                binding.cardEmpty.visibility =
                    if (records.isEmpty()) View.VISIBLE else View.GONE
                binding.rvHistory.visibility =
                    if (records.isEmpty()) View.GONE else View.VISIBLE

                binding.tvHistoryCount.text = "共${records.size}条"

                toggleLoading(false)

            } catch (e: Exception) {
                e.printStackTrace()
                toggleLoading(false)
                Snackbar.make(
                    binding.root,
                    getString(R.string.checkin_stat_error_load),
                    Snackbar.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun filterByPeriod(all: List<CheckinRecord>): List<CheckinRecord> {
        val calendar = Calendar.getInstance()
        val todayStart = dateFullSdf.format(calendar.time)

        val daysAgo = if (currentPeriod == 0) 7 else 30
        calendar.add(Calendar.DAY_OF_YEAR, -(daysAgo - 1))
        val startDate = dateFullSdf.format(calendar.time)

        return all.filter { record ->
            val recordDate = record.time?.substringBefore(" ")?.substringBefore("T") ?: return@filter false
            recordDate in startDate..todayStart
        }.sortedByDescending { it.time }
    }

    private fun refreshLineChart(records: List<CheckinRecord>) {
        val chart = binding.lcTrend

        val calendar = Calendar.getInstance()
        val fullDates = mutableListOf<String>()
        val displayLabels = mutableListOf<String>()
        val daysCount = if (currentPeriod == 0) 7 else 30

        calendar.add(Calendar.DAY_OF_YEAR, -(daysCount - 1))
        for (i in 0 until daysCount) {
            fullDates.add(dateFullSdf.format(calendar.time))
            displayLabels.add(dateDisplaySdf.format(calendar.time))
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        val countMap = LinkedHashMap<String, Int>()
        fullDates.forEach { countMap[it] = 0 }

        records.forEach { record ->
            val datePart = record.time?.substringBefore(" ")?.substringBefore("T") ?: return@forEach
            if (countMap.containsKey(datePart)) {
                countMap[datePart] = countMap[datePart]!! + 1
            }
        }

        val entries = countMap.entries.mapIndexed { index, (_, count) ->
            Entry(index.toFloat(), count.toFloat())
        }

        val totalCount = countMap.values.sum()
        binding.tvLineTotal.text = "${totalCount}次"

        val dataSet = LineDataSet(entries, "打卡次数").apply {
            color = colorPrimary
            valueTextColor = colorTextSecondary
            valueTextSize = 10f
            lineWidth = 2.5f
            circleRadius = 4f
            setCircleColor(colorPrimary)
            setDrawCircleHole(true)
            circleHoleRadius = 2f
            circleHoleColor = Color.WHITE

            setDrawFilled(true)
            fillDrawable = null
            fillColor = colorPrimaryFill
            fillAlpha = 40

            mode = LineDataSet.Mode.CUBIC_BEZIER
            cubicIntensity = 0.2f

            valueFormatter = object : ValueFormatter() {
                override fun getFormattedValue(value: Float): String =
                    if (value == 0f) "" else value.toInt().toString()
            }

            highLightColor = colorSecondary
            setDrawHorizontalHighlightIndicator(false)
            highlightLineWidth = 1.5f
        }

        chart.apply {
            data = LineData(dataSet as ILineDataSet)
            xAxis.valueFormatter = IndexAxisValueFormatter(displayLabels)
            xAxis.labelCount = minOf(daysCount, 7)

            axisLeft.axisMinimum = 0f
            axisLeft.granularity = 1f

            animateXY(1200, 800)
            invalidate()
        }
    }

    private fun refreshBarChart(records: List<CheckinRecord>) {
        val chart = binding.bcType

        val typeCountMap = LinkedHashMap<String, Int>()

        records.forEach { record ->
            val type = record.type?.trim()?.ifEmpty { null } ?: "其他"
            typeCountMap[type] = (typeCountMap[type] ?: 0) + 1
        }

        val sortedEntries = typeCountMap.entries.sortedByDescending { it.value }
        val labels = sortedEntries.map { it.key }
        val counts = sortedEntries.map { it.value }

        binding.tvBarTotal.text = "${labels.size}种"

        if (labels.isEmpty()) {
            chart.clear()
            chart.invalidate()
            return
        }

        val entries = counts.mapIndexed { index, count ->
            BarEntry(index.toFloat(), count.toFloat())
        }

        val barColors = labels.mapIndexed { index, label ->
            when {
                label.contains("学习") || label.contains("study", ignoreCase = true) -> colorStudy
                label.contains("运动") || label.contains("sport", ignoreCase = true) -> colorSport
                label.contains("作息") || label.contains("routine", ignoreCase = true) -> colorRoutine
                else -> when (index % 3) {
                    0 -> colorPrimary
                    1 -> colorSecondary
                    2 -> colorStudy
                    else -> colorPrimary
                }
            }
        }

        val dataSet = BarDataSet(entries, "").apply {
            colors = barColors
            valueTextColor = colorTextSecondary
            valueTextSize = 11f
            valueFormatter = object : ValueFormatter() {
                override fun getFormattedValue(value: Float): String =
                    if (value == 0f) "" else value.toInt().toString()
            }
            barBorderWidth = 0f
        }

        chart.apply {
            data = BarData(dataSet).apply { barWidth = 0.5f }

            xAxis.apply {
                valueFormatter = IndexAxisValueFormatter(labels)
                setDrawGridLines(false)
                labelCount = labels.size
            }

            axisLeft.apply {
                axisMinimum = 0f
                granularity = 1f
            }

            setVisibleXRangeMaximum(labels.size.coerceAtLeast(3).toFloat())
            moveViewToX(0f)

            animateY(1000)
            invalidate()
        }
    }

    private fun setupRecyclerView() {
        historyAdapter = CheckinHistoryAdapter()
        binding.rvHistory.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = historyAdapter
        }
    }

    private fun toggleLoading(show: Boolean) {
        binding.flLoadingOverlay.visibility = if (show) View.VISIBLE else View.GONE

        if (show) {
            binding.flLoadingOverlay.alpha = 0f
            binding.flLoadingOverlay.animate()
                .alpha(1f)
                .setDuration(200)
                .start()
        }
    }

    private inner class CheckinHistoryAdapter :
        RecyclerView.Adapter<CheckinHistoryAdapter.ViewHolder>() {

        private val items = mutableListOf<CheckinRecord>()

        fun setItems(newItems: List<CheckinRecord>) {
            items.clear()
            items.addAll(newItems)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            return ViewHolder(
                LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_checkin_stat_ckw, parent, false)
            )
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(items[position])
        }

        override fun getItemCount(): Int = items.size

        inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val viewColorBar: View = itemView.findViewById(R.id.view_type_bar)
            private val tvDate: TextView = itemView.findViewById(R.id.tv_item_date)
            private val tvWeekday: TextView = itemView.findViewById(R.id.tv_item_weekday)
            private val tvType: TextView = itemView.findViewById(R.id.tv_item_type)
            private val tvRemark: TextView = itemView.findViewById(R.id.tv_item_remark)
            private val tvTime: TextView = itemView.findViewById(R.id.tv_item_time)
            private val tvStatus: TextView = itemView.findViewById(R.id.tv_item_status)

            fun bind(record: CheckinRecord) {
                val datePart: String
                val timePart: String
                val recordTime = record.time ?: ""
                val spaceIdx = recordTime.indexOf(" ")
                if (spaceIdx > 0) {
                    datePart = recordTime.substring(0, spaceIdx)
                    timePart = recordTime.substring(spaceIdx + 1)
                } else {
                    datePart = recordTime
                    timePart = ""
                }

                val parsed = try {
                    val inputSdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    val date = inputSdf.parse(datePart)
                    if (date != null) {
                        val dateFmt = SimpleDateFormat("M月d日", Locale.CHINESE)
                        val weekFmt = SimpleDateFormat("EEEE", Locale.CHINESE)
                        Pair(dateFmt.format(date), weekFmt.format(date))
                    } else null
                } catch (e: Exception) {
                    null
                }

                tvDate.text = parsed?.first ?: datePart
                tvWeekday.text = parsed?.second ?: ""
                tvTime.text = timePart

                val type = record.type?.trim()?.ifEmpty { null } ?: "其他"
                tvType.text = type

                val barColor = when {
                    type.contains("学习") -> colorStudy
                    type.contains("运动") -> colorSport
                    type.contains("作息") -> colorRoutine
                    else -> colorPrimary
                }
                viewColorBar.setBackgroundColor(barColor)
                tvType.setTextColor(barColor)

                if (record.remark.isNullOrEmpty()) {
                    tvRemark.visibility = View.GONE
                } else {
                    tvRemark.visibility = View.VISIBLE
                    tvRemark.text = record.remark
                }

                val isComplete = record.isComplete == 1
                tvStatus.text = if (isComplete) "✅ 已打卡" else "⏳ 未完成"
                tvStatus.setTextColor(
                    if (isComplete) colorPrimary else colorTextTertiary
                )

                itemView.setOnClickListener {
                    val msg = "${type} · ${tvDate.text} · ${if (isComplete) "已完成" else "未完成"}"
                    Snackbar.make(binding.root, msg, Snackbar.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun refreshData() {
        loadAllData()
    }
}
