package com.example.ckwapp

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.View
import android.widget.RadioButton
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.example.ckwapp.data.CkwDbHelper
import com.example.ckwapp.data.CkwDbHelper.CheckinRecord
import com.example.qingyoucampus.R
import com.example.qingyoucampus.databinding.ActivityCheckinDetailCkwBinding
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 青柚校园 · 打卡详情/编辑页 Activity
 */
class CkwCheckinDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCheckinDetailCkwBinding
    private lateinit var dbHelper: CkwDbHelper

    private var editRecordId: Long? = null
    private var selectedPhotoPath: String? = null
    private var cameraImageUri: Uri? = null

    private val currentUsername: String
        get() = CkwLoginActivity.getLoggedInUsername(this) ?: ""

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && cameraImageUri != null) {
            selectedPhotoPath = saveCameraImageToFile(cameraImageUri!!)
            loadPhotoPreview()
        }
    }

    private val albumLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            selectedPhotoPath = copyUriToFile(it)
            loadPhotoPreview()
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera() else {
            Toast.makeText(this, "需要相机权限才能拍照", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCheckinDetailCkwBinding.inflate(layoutInflater)
        setContentView(binding.root)
        dbHelper = CkwDbHelper.getInstance(this)

        editRecordId = intent.getLongExtra("checkin_id", -1).takeIf { it > 0 }

        setupToolbar()
        setupPhotoClick()
        setupSubmitButton()
        loadHistory()

        if (editRecordId != null) {
            loadExistingRecord()
        }
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.tbCheckin)
        supportActionBar?.apply {
            title = if (editRecordId != null) "编辑打卡" else "新增打卡"
            setDisplayHomeAsUpEnabled(true)
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun setupPhotoClick() {
        binding.flPhoto.setOnClickListener {
            val options = arrayOf("拍照", "从相册选择")
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("选择照片")
                .setItems(options) { _, which ->
                    when (which) {
                        0 -> checkCameraPermission()
                        1 -> albumLauncher.launch("image/*")
                    }
                }
                .show()
        }
    }

    private fun setupSubmitButton() {
        binding.btnSubmit.setOnClickListener {
            saveCheckin()
        }
    }

    private fun checkCameraPermission() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            if (checkSelfPermission(android.Manifest.permission.CAMERA)
                == android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                launchCamera()
            } else {
                cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
            }
        } else {
            launchCamera()
        }
    }

    private fun launchCamera() {
        val photoFile = File(
            getExternalFilesDir(Environment.DIRECTORY_PICTURES),
            "checkin_${System.currentTimeMillis()}.jpg"
        )
        cameraImageUri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            photoFile
        )
        cameraLauncher.launch(cameraImageUri)
    }

    private fun saveCameraImageToFile(uri: Uri): String? {
        return try {
            val inputStream = contentResolver.openInputStream(uri) ?: return null
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()
            val dir = File(filesDir, "checkin_photos")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            bitmap.recycle()
            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun copyUriToFile(uri: Uri): String? {
        return try {
            val inputStream = contentResolver.openInputStream(uri) ?: return null
            val dir = File(filesDir, "checkin_photos")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                inputStream.copyTo(out)
            }
            inputStream.close()
            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun loadPhotoPreview() {
        val path = selectedPhotoPath
        if (path != null && File(path).exists()) {
            val bitmap = BitmapFactory.decodeFile(path)
            binding.ivPhoto.setImageBitmap(bitmap)
            binding.ivPhoto.scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            binding.tvPhotoHint.visibility = View.GONE
        }
    }

    private fun loadExistingRecord() {
        val record = dbHelper.queryCheckinById(editRecordId!!) ?: return

        when (record.type) {
            "学习" -> binding.rbStudy.isChecked = true
            "运动" -> binding.rbSport.isChecked = true
            else -> binding.rbRoutine.isChecked = true
        }

        if (!record.remark.isNullOrEmpty()) {
            binding.etRemark.setText(record.remark)
        }

        if (!record.imagePath.isNullOrEmpty() && File(record.imagePath).exists()) {
            selectedPhotoPath = record.imagePath
            loadPhotoPreview()
        }
    }

    private fun saveCheckin() {
        val type = when {
            binding.rbStudy.isChecked -> "学习"
            binding.rbSport.isChecked -> "运动"
            else -> "作息"
        }

        val remark = binding.etRemark.text?.toString()?.trim() ?: ""
        val timeSdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val currentTime = timeSdf.format(Date())

        if (editRecordId != null) {
            val rows = dbHelper.updateCheckin(
                id = editRecordId!!,
                type = type,
                remark = remark.ifEmpty { null },
                imagePath = selectedPhotoPath,
                isComplete = 1
            )
            if (rows > 0) {
                Toast.makeText(this, "打卡已更新", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                Toast.makeText(this, "更新失败，请重试", Toast.LENGTH_SHORT).show()
            }
        } else {
            val newId = dbHelper.insertCheckin(
                type = type,
                time = currentTime,
                remark = remark.ifEmpty { null },
                imagePath = selectedPhotoPath,
                isComplete = 1,
                username = currentUsername
            )
            if (newId > 0) {
                Toast.makeText(this, "打卡成功！", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                Toast.makeText(this, "打卡失败，请重试", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun loadHistory() {
        val records = dbHelper.queryAllCheckins(currentUsername)
        binding.tvRecordCount.text = "共 ${records.size} 条"

        if (records.isEmpty()) {
            binding.tvNoRecords.visibility = View.VISIBLE
            binding.historyContainer.visibility = View.GONE
            return
        }

        binding.tvNoRecords.visibility = View.GONE
        binding.historyContainer.visibility = View.VISIBLE
        binding.historyContainer.removeAllViews()

        records.take(5).forEach { record ->
            val itemView = layoutInflater.inflate(
                R.layout.item_checkin_stat_ckw,
                binding.historyContainer,
                false
            )
            val typeView = itemView.findViewById<android.widget.TextView>(R.id.tv_item_type)
            val dateView = itemView.findViewById<android.widget.TextView>(R.id.tv_item_date)
            val remarkView = itemView.findViewById<android.widget.TextView>(R.id.tv_item_remark)

            typeView?.text = record.type
            dateView?.text = record.time?.substringBefore(" ") ?: ""
            remarkView?.text = record.remark ?: "无备注"

            itemView.setOnClickListener {
                val intent = Intent(this, CkwCheckinDetailActivity::class.java).apply {
                    putExtra("checkin_id", record.id)
                }
                startActivity(intent)
            }
            binding.historyContainer.addView(itemView)
        }
    }
}
