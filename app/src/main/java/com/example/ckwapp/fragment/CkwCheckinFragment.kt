package com.example.ckwapp.fragment

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import com.example.ckwapp.CkwLoginActivity
import com.example.ckwapp.data.CkwDbHelper
import com.example.ckwapp.data.CkwDbHelper.CheckinRecord
import com.example.qingyoucampus.R
import com.example.qingyoucampus.databinding.FragmentCheckinCkwBinding
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.components.YAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet
import com.google.android.material.snackbar.Snackbar
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

/**
 * 青柚校园 · 打卡首页 Fragment
 */
class CkwCheckinFragment : Fragment() {

    private var _binding: FragmentCheckinCkwBinding? = null
    private val binding get() = _binding!!

    private val dbHelper by lazy { CkwDbHelper.getInstance(requireContext()) }

    private val currentUsername: String
        get() = CkwLoginActivity.getLoggedInUsername(requireContext()) ?: ""

    private var filterType: String? = null

    private var dialogSelectedUri: Uri? = null
    private var dialogPersistentPath: String? = null
    private var dialogCameraUri: Uri? = null

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && dialogCameraUri != null) {
            val path = copyUriToInternal(dialogCameraUri!!)
            if (path != null) {
                dialogSelectedUri = Uri.fromFile(File(path))
                dialogPersistentPath = path
            }
        }
    }

    private val albumLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val path = copyUriToInternal(uri)
            if (path != null) {
                dialogSelectedUri = Uri.fromFile(File(path))
                dialogPersistentPath = path
            }
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera() else Snackbar.make(binding.root, "需要相机权限", Snackbar.LENGTH_SHORT).show()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCheckinCkwBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupTodayOverview()
        setupTrendChart()
        setupChipFilter()
        loadRecords()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun setupTodayOverview() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val displayDate = SimpleDateFormat("M月d日 EEEE", Locale.CHINESE).format(Date())

        val records = dbHelper.queryAllCheckins(currentUsername)
        val todayChecked = records.any { it.time?.startsWith(today) == true }

        val streakCount = calculateStreak(records)

        binding.tvTodayDate.text = displayDate
        binding.tvCheckinStatus.text = if (todayChecked)
            getString(R.string.checkin_today_checked)
        else
            getString(R.string.checkin_today_unchecked)

        binding.tvStreakCount.text = "$streakCount"
    }

    private fun calculateStreak(records: List<CheckinRecord>): Int {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val checkedDays = records.mapNotNull { record ->
            record.time?.substringBefore(" ")
        }.toSet()

        val cal = Calendar.getInstance()
        var streak = 0
        while (true) {
            val dayStr = sdf.format(cal.time)
            if (checkedDays.contains(dayStr)) {
                streak++
                cal.add(Calendar.DAY_OF_MONTH, -1)
            } else {
                if (streak == 0) cal.add(Calendar.DAY_OF_MONTH, -1)
                else break
            }
            if (streak == 0 && !checkedDays.contains(sdf.format(cal.time))) break
        }
        return streak
    }

    private fun setupTrendChart() {
        val chart: LineChart = binding.lcTrend

        val sdf = SimpleDateFormat("MM-dd", Locale.getDefault())
        val dateSdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, -6)

        val records = dbHelper.queryAllCheckins(currentUsername)
        val countByDay = mutableMapOf<String, Int>()
        records.forEach { record ->
            val day = record.time?.substringBefore(" ")
            if (day != null) countByDay[day] = (countByDay[day] ?: 0) + 1
        }

        val entries = mutableListOf<Entry>()
        val labels = mutableListOf<String>()

        for (i in 0..6) {
            val dayStr = dateSdf.format(cal.time)
            entries.add(Entry(i.toFloat(), (countByDay[dayStr] ?: 0).toFloat()))
            labels.add(sdf.format(cal.time))
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }

        val dataSet = LineDataSet(entries, "打卡次数").apply {
            color = Color.parseColor("#48BB78")
            valueTextColor = Color.parseColor("#666666")
            valueTextSize = 10f
            lineWidth = 2.5f
            circleRadius = 4f
            setCircleColor(Color.parseColor("#48BB78"))
            circleHoleRadius = 2f
            setDrawCircleHole(true)
            circleHoleColor = Color.WHITE
            setDrawFilled(true)
            fillColor = Color.parseColor("#C6F6D5")
            fillAlpha = 50
            mode = LineDataSet.Mode.CUBIC_BEZIER
            cubicIntensity = 0.2f
            setDrawValues(true)
        }

        chart.apply {
            data = LineData(dataSet as ILineDataSet)
            description.isEnabled = false
            legend.isEnabled = false
            setTouchEnabled(true)
            isDragEnabled = true
            setScaleEnabled(false)
            setPinchZoom(false)
            setExtraOffsets(8f, 8f, 8f, 8f)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                granularity = 1f
                textColor = Color.parseColor("#999999")
                textSize = 10f
                valueFormatter = object : ValueFormatter() {
                    override fun getFormattedValue(value: Float): String {
                        val idx = value.toInt()
                        return if (idx in labels.indices) labels[idx] else ""
                    }
                }
            }

            axisLeft.apply {
                setDrawGridLines(true)
                gridColor = Color.parseColor("#F0F0F0")
                axisMinimum = 0f
                granularity = 1f
                textColor = Color.parseColor("#999999")
                textSize = 10f
            }

            axisRight.isEnabled = false

            animateXY(800, 500)
            invalidate()
        }
    }

    private fun setupChipFilter() {
        binding.cgType.setOnCheckedStateChangeListener { group, checkedIds ->
            filterType = when (checkedIds.firstOrNull()) {
                R.id.chip_routine -> getString(R.string.type_routine)
                R.id.chip_study   -> getString(R.string.type_study)
                R.id.chip_sport   -> getString(R.string.type_sport)
                else              -> null
            }
            loadRecords()
        }
    }

    private fun loadRecords() {
        val all = dbHelper.queryAllCheckins(currentUsername)
        val filtered = if (filterType == null) all
            else all.filter { it.type == filterType }

        val container = binding.historyContainer
        container.removeAllViews()

        binding.tvRecordCount.text = getString(R.string.format_record_count, filtered.size)

        if (filtered.isEmpty()) {
            binding.cardEmpty.visibility = View.VISIBLE
            return
        }

        binding.cardEmpty.visibility = View.GONE
        val inflater = LayoutInflater.from(requireContext())

        for (record in filtered) {
            val itemView = inflater.inflate(R.layout.item_checkin_record_ckw, container, false)

            val tvType: TextView = itemView.findViewById(R.id.tv_record_type)
            val tvTime: TextView = itemView.findViewById(R.id.tv_record_time)
            val tvRemark: TextView = itemView.findViewById(R.id.tv_record_remark)
            val ivPhoto: ImageView = itemView.findViewById(R.id.iv_record_photo)

            tvType.text = record.type
            tvType.backgroundTintList = android.content.res.ColorStateList.valueOf(
                when (record.type) {
                    getString(R.string.type_study) -> Color.parseColor("#3182CE")
                    getString(R.string.type_sport) -> Color.parseColor("#FF9A3C")
                    else                           -> Color.parseColor("#48BB78")
                }
            )

            tvTime.text = record.time

            if (record.remark.isNullOrEmpty()) {
                tvRemark.visibility = View.GONE
            } else {
                tvRemark.visibility = View.VISIBLE
                tvRemark.text = record.remark
            }

            if (record.imagePath != null) {
                val imgFile = File(record.imagePath)
                if (imgFile.exists() && imgFile.length() > 0) {
                    ivPhoto.visibility = View.VISIBLE
                    val thumb = decodeSampledBitmapFromPath(record.imagePath, 400, 300)
                    if (thumb != null) ivPhoto.setImageBitmap(thumb) else ivPhoto.visibility = View.GONE
                } else {
                    ivPhoto.visibility = View.GONE
                }
            } else {
                ivPhoto.visibility = View.GONE
            }

            itemView.setOnClickListener { showCheckinDetail(record) }
            container.addView(itemView)
        }
    }

    private fun showCheckinDetail(record: CheckinRecord) {
        val scrollView = ScrollView(requireContext()).apply { setPadding(0, 8, 0, 0) }
        val detailLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 16, 24, 8)
        }

        detailLayout.addView(TextView(requireContext()).apply {
            text = record.type; textSize = 20f; setTextColor(Color.parseColor("#1A1A1A"))
            setTypeface(null, Typeface.BOLD)
        })
        detailLayout.addView(TextView(requireContext()).apply {
            text = record.time; textSize = 13f; setTextColor(Color.parseColor("#999999"))
            setPadding(0, 8, 0, 0)
        })
        if (!record.remark.isNullOrEmpty()) {
            detailLayout.addView(TextView(requireContext()).apply {
                text = "备注：${record.remark}"; textSize = 15f; setTextColor(Color.parseColor("#666666"))
                setPadding(0, 16, 0, 0)
            })
        }
        if (record.imagePath != null) {
            val imgFile = File(record.imagePath)
            if (imgFile.exists() && imgFile.length() > 0) {
                val img = ImageView(requireContext()).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 500)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setPadding(0, 16, 0, 0)
                    val bmp = decodeSampledBitmapFromPath(record.imagePath, 1200, 1200)
                    if (bmp != null) setImageBitmap(bmp)
                }
                detailLayout.addView(img)
            }
        }

        scrollView.addView(detailLayout)
        AlertDialog.Builder(requireContext())
            .setTitle("打卡详情")
            .setView(scrollView)
            .setPositiveButton("关闭", null)
            .show()
    }

    private fun launchCamera() {
        val uri = createCameraImageUri() ?: run {
            Snackbar.make(binding.root, "无法创建图片文件", Snackbar.LENGTH_SHORT).show()
            return
        }
        dialogCameraUri = uri
        cameraLauncher.launch(uri)
    }

    private fun createCameraImageUri(): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "CK_${System.currentTimeMillis()}.jpg")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/青柚校园")
                }
                requireContext().contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            } else {
                val dir = File(requireContext().filesDir, "camera_temp")
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, "CK_${System.currentTimeMillis()}.jpg")
                FileProvider.getUriForFile(requireContext(), "${requireContext().packageName}.fileprovider", file)
            }
        } catch (e: Exception) { e.printStackTrace(); null }
    }

    private fun copyUriToInternal(uri: Uri): String? {
        return try {
            val dir = File(requireContext().filesDir, "images")
            if (!dir.exists()) dir.mkdirs()
            val dest = File(dir, "CK_${System.currentTimeMillis()}.jpg")
            requireContext().contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            dest.absolutePath
        } catch (e: Exception) { e.printStackTrace(); null }
    }

    private fun decodeSampledBitmapFromPath(path: String, reqW: Int, reqH: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            opts.inSampleSize = calculateSampleSize(opts, reqW, reqH)
            opts.inJustDecodeBounds = false
            BitmapFactory.decodeFile(path, opts)
        } catch (e: Exception) { e.printStackTrace(); null }
    }

    private fun calculateSampleSize(opts: BitmapFactory.Options, reqW: Int, reqH: Int): Int {
        val (w, h) = opts.outWidth to opts.outHeight
        var sampleSize = 1
        if (h > reqH || w > reqW) {
            while (h / sampleSize / 2 >= reqH && w / sampleSize / 2 >= reqW) sampleSize *= 2
        }
        return sampleSize
    }

    fun showCheckinFormDialog() {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 16, 24, 8)
        }

        val rgType = RadioGroup(requireContext()).apply {
            orientation = RadioGroup.HORIZONTAL
            setPadding(0, 0, 0, 12)
        }
        listOf(
            getString(R.string.type_routine) to RadioButton(requireContext()).apply { id = View.generateViewId() },
            getString(R.string.type_study)   to RadioButton(requireContext()).apply { id = View.generateViewId() },
            getString(R.string.type_sport)   to RadioButton(requireContext()).apply { id = View.generateViewId() }
        ).forEach { (label, rb) ->
            rb.text = label; rgType.addView(rb)
        }
        container.addView(TextView(requireContext()).apply {
            text = getString(R.string.label_checkin_type); textSize = 14f
            setTextColor(Color.parseColor("#1A1A1A")); setPadding(0, 0, 0, 8)
        })
        container.addView(rgType)

        container.addView(TextView(requireContext()).apply {
            text = getString(R.string.label_remark); textSize = 14f
            setTextColor(Color.parseColor("#1A1A1A")); setPadding(0, 12, 0, 8)
        })
        val etRemark = EditText(requireContext()).apply {
            hint = getString(R.string.hint_remark); textSize = 14f
            maxLines = 3; inputType = android.text.InputType.TYPE_CLASS_TEXT
            setPadding(16, 12, 16, 12)
            setBackgroundResource(R.drawable.bg_edittext)
        }
        container.addView(etRemark)

        val btnPhoto = Button(requireContext()).apply {
            text = getString(R.string.hint_photo)
            setBackgroundColor(Color.parseColor("#E6FFED"))
            setTextColor(Color.parseColor("#48BB78"))
            setPadding(24, 10, 24, 10)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 16, 0, 0) }
        }
        container.addView(btnPhoto)

        dialogSelectedUri = null; dialogPersistentPath = null; dialogCameraUri = null

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle("快速打卡")
            .setView(container)
            .setPositiveButton(getString(R.string.btn_submit_checkin)) { _, _ ->
                val type = when (rgType.checkedRadioButtonId) {
                    rgType.getChildAt(1).id -> getString(R.string.type_study)
                    rgType.getChildAt(2).id -> getString(R.string.type_sport)
                    else                    -> getString(R.string.type_routine)
                }
                val remark = etRemark.text?.toString()?.trim()?.ifEmpty { null }
                val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

                val result = dbHelper.insertCheckin(
                    type = type, time = time, remark = remark,
                    imagePath = dialogPersistentPath, isComplete = 1,
                    username = currentUsername
                )
                if (result > 0) {
                    Toast.makeText(requireContext(), "打卡成功！", Toast.LENGTH_SHORT).show()
                    setupTodayOverview()
                    setupTrendChart()
                    loadRecords()
                } else {
                    Snackbar.make(binding.root, "提交失败，请重试", Snackbar.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("取消", null)
            .create()

        btnPhoto.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("选择图片")
                .setItems(arrayOf("拍照", "从相册选择")) { _, which ->
                    when (which) {
                        0 -> {
                            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                                == PackageManager.PERMISSION_GRANTED
                            ) launchCamera()
                            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                        1 -> albumLauncher.launch("image/*")
                    }
                }
                .show()
        }

        dialog.show()
    }
}
