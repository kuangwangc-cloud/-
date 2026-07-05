package com.example.ckwapp.fragment

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.ckwapp.CkwLoginActivity
import com.example.ckwapp.data.CkwDbHelper
import com.example.qingyoucampus.databinding.FragmentCheckinChartCkwBinding
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 打卡数据统计 Fragment
 * - 折线图：近7天打卡完成次数趋势（按 isComplete=1 统计）
 * - 柱状图：不同打卡类型（作息/学习/运动）占比
 */
class CkwCheckinChartFragment : Fragment() {

    // ==================== ViewBinding ====================
    private var _binding: FragmentCheckinChartCkwBinding? = null
    private val binding get() = _binding!!

    private lateinit var dbHelper: CkwDbHelper

    /** 当前登录用户名 */
    private val currentUsername: String
        get() = CkwLoginActivity.getLoggedInUsername(requireContext()) ?: ""

    // ==================== 图表颜色常量 ====================
    private val colorPrimary = Color.parseColor("#4CAF50")
    private val colorSecondary = Color.parseColor("#FF9800")
    private val colorTextSecondary = Color.parseColor("#666666")
    private val colorGrid = Color.TRANSPARENT

    // ==================== Lifecycle ====================

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCheckinChartCkwBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        dbHelper = CkwDbHelper.getInstance(requireContext())
        setupLineChart()
        setupBarChart()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    // ================================================================
    //                     折线图：近7天打卡完成次数趋势
    // ================================================================

    private fun setupLineChart() {
        val (labels, entries) = loadSevenDayTrend()

        val dataSet = LineDataSet(entries, "完成次数").apply {
            color = colorPrimary
            valueTextColor = colorTextSecondary
            valueTextSize = 12f
            lineWidth = 2.5f
            circleRadius = 4f
            setCircleColor(colorPrimary)
            setDrawCircleHole(false)
            setDrawValues(false)
            mode = LineDataSet.Mode.CUBIC_BEZIER
            setDrawFilled(true)
            fillDrawable = null
            fillColor = Color.parseColor("#334CAF50")
            highLightColor = colorSecondary
        }

        binding.lcTrend.apply {
            configureChartStyle(this)
            data = LineData(dataSet)

            xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            axisLeft.axisMinimum = 0f
            axisLeft.granularity = 1f

            animateX(800)
            invalidate()
        }
    }

    /**
     * 从数据库查询近7天打卡完成次数
     * @return Pair<日期标签列表, Entry列表>
     */
    private fun loadSevenDayTrend(): Pair<List<String>, List<Entry>> {
        val dateSdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val displaySdf = SimpleDateFormat("MM/dd", Locale.getDefault())
        val calendar = Calendar.getInstance()

        // 生成近7天日期映射 (yyyy-MM-dd → 0)
        val dateCountMap = LinkedHashMap<String, Int>()
        val displayLabels = mutableListOf<String>()
        calendar.add(Calendar.DAY_OF_YEAR, -6)
        for (i in 0..6) {
            val dateStr = dateSdf.format(calendar.time)
            dateCountMap[dateStr] = 0
            displayLabels.add(displaySdf.format(calendar.time))
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        // 遍历打卡记录，按日期统计已完成次数
        dbHelper.queryAllCheckins(currentUsername)
            .filter { it.isComplete == 1 }
            .forEach { record ->
                // 解析时间字段中的日期部分（格式："yyyy-MM-dd HH:mm:ss" 或 "yyyy-MM-dd"）
                val datePart = record.time.substringBefore(" ").substringBefore("T")
                if (dateCountMap.containsKey(datePart)) {
                    dateCountMap[datePart] = dateCountMap[datePart]!! + 1
                }
            }

        // 转换为图表 Entry
        val entries = dateCountMap.values.mapIndexed { index, count ->
            Entry(index.toFloat(), count.toFloat())
        }

        return Pair(displayLabels, entries)
    }

    // ================================================================
    //                     柱状图：打卡类型占比
    // ================================================================

    private fun setupBarChart() {
        val labels = listOf("作息", "学习", "运动")
        val typeEntries = loadTypeDistribution()

        val barDataSet = BarDataSet(typeEntries, "").apply {
            // 为每个柱子设置不同颜色：主色 / 辅助色 / 两者渐变
            colors = listOf(
                colorPrimary,
                colorSecondary,
                Color.parseColor("#FFB74D")
            )
            valueTextColor = colorTextSecondary
            valueTextSize = 12f
            barBorderWidth = 0f
            highLightColor = Color.parseColor("#333333")
        }

        binding.bcType.apply {
            configureChartStyle(this)
            data = BarData(barDataSet).apply {
                barWidth = 0.5f
            }

            xAxis.apply {
                valueFormatter = IndexAxisValueFormatter(labels)
                setDrawGridLines(false)
            }
            axisLeft.apply {
                axisMinimum = 0f
                granularity = 1f
                valueFormatter = object : ValueFormatter() {
                    override fun getFormattedValue(value: Float): String =
                        if (value == value.toLong().toFloat()) value.toLong().toString() else ""
                }
            }

            animateY(800)
            invalidate()
        }
    }

    /**
     * 从数据库统计各打卡类型数量
     * @return 三个 BarEntry（作息/学习/运动）
     */
    private fun loadTypeDistribution(): List<BarEntry> {
        val typeCountMap = mutableMapOf("作息" to 0, "学习" to 0, "运动" to 0)

        dbHelper.queryAllCheckins(currentUsername).forEach { record ->
            val type = record.type
            if (typeCountMap.containsKey(type)) {
                typeCountMap[type] = typeCountMap[type]!! + 1
            }
        }

        return typeCountMap.values.mapIndexed { index, count ->
            BarEntry(index.toFloat(), count.toFloat())
        }
    }

    // ================================================================
    //                     图表通用样式配置
    // ================================================================

    /** 配置折线图表通用样式 */
    private fun configureChartStyle(chart: LineChart) {
        chart.apply {
            description.isEnabled = false
            setTouchEnabled(true)
            setDragEnabled(true)
            setScaleEnabled(false)
            setPinchZoom(false)
            setDrawGridBackground(false)
            setExtraOffsets(8f, 8f, 8f, 8f)
            setNoDataText("暂无打卡数据，快去打卡吧~")
            setNoDataTextColor(colorTextSecondary)

            // X 轴
            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                setDrawAxisLine(true)
                axisLineColor = colorGrid
                textSize = 12f
                textColor = colorTextSecondary
                granularity = 1f
                setAvoidFirstLastClipping(true)
            }

            // 左 Y 轴
            axisLeft.apply {
                setDrawGridLines(false)
                setDrawAxisLine(false)
                textSize = 12f
                textColor = colorTextSecondary
            }

            // 右 Y 轴（隐藏）
            axisRight.isEnabled = false

            // 图例
            legend.textSize = 12f
            legend.textColor = colorTextSecondary
            legend.verticalAlignment = com.github.mikephil.charting.components.Legend.LegendVerticalAlignment.TOP
            legend.horizontalAlignment = com.github.mikephil.charting.components.Legend.LegendHorizontalAlignment.RIGHT
            legend.orientation = com.github.mikephil.charting.components.Legend.LegendOrientation.HORIZONTAL
            legend.setDrawInside(false)
        }
    }

    /** 配置柱状图表通用样式 */
    private fun configureChartStyle(chart: BarChart) {
        chart.apply {
            description.isEnabled = false
            setTouchEnabled(true)
            setDragEnabled(false)
            setScaleEnabled(false)
            setPinchZoom(false)
            setDrawGridBackground(false)
            setExtraOffsets(8f, 8f, 8f, 8f)
            setNoDataText("暂无打卡数据，快去打卡吧~")
            setNoDataTextColor(colorTextSecondary)

            // X 轴
            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                setDrawAxisLine(true)
                axisLineColor = colorGrid
                textSize = 12f
                textColor = colorTextSecondary
                granularity = 1f
                setAvoidFirstLastClipping(true)
            }

            // 左 Y 轴
            axisLeft.apply {
                setDrawGridLines(false)
                setDrawAxisLine(false)
                textSize = 12f
                textColor = colorTextSecondary
            }

            // 右 Y 轴（隐藏）
            axisRight.isEnabled = false

            // 图例
            legend.isEnabled = false
        }
    }
}
