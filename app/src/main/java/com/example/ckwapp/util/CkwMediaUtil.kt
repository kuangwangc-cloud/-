package com.example.ckwapp.util

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ============================================================================
 * 青柚校园 - 多媒体工具类
 *
 * 提供相机拍照 & 相册选图功能，适配 Android 7.0~13+ 文件存储。
 *
 * 【权限申请】配合 PermissionsDispatcher 在 Activity 中使用：
 * ```
 * @NeedsPermission(Manifest.permission.CAMERA)
 * fun onOpenCamera() {
 *     CkwMediaUtil.openCamera(this, REQ_CAMERA)
 * }
 *
 * @OnShowRationale(Manifest.permission.CAMERA)
 * fun showCameraRationale(request: PermissionRequest) {
 *     AlertDialog.Builder(this)
 *         .setMessage("需要使用相机进行打卡拍照")
 *         .setPositiveButton("允许") { _, _ -> request.proceed() }
 *         .setNegativeButton("拒绝") { _, _ -> request.cancel() }
 *         .show()
 * }
 * ```
 * ============================================================================
 */
object CkwMediaUtil {

    // ==================== 请求码常量 ====================

    /** 相机拍摄请求码 */
    const val REQ_CAMERA = 1001

    /** 相册选择请求码 */
    const val REQ_ALBUM = 1002

    // ==================== FileProvider Authority ====================

    private const val FILE_PROVIDER_AUTHORITY_SUFFIX = ".fileprovider"

    /**
     * 获取当前应用 FileProvider 的 authority
     * 格式：包名.fileprovider
     */
    private fun getAuthority(context: Context): String =
        "${context.packageName}$FILE_PROVIDER_AUTHORITY_SUFFIX"

    // ================================================================
    //                      openCamera - 打开相机拍照
    // ================================================================

    /** 缓存当前拍照保存的文件路径（路径字符串） */
    private var pendingPhotoPath: String? = null

    /** 缓存当前拍照保存的 Uri（Android 10+ 使用 MediaStore Uri） */
    private var pendingPhotoUri: Uri? = null

    /**
     * 返回拍照文件路径（在 onActivityResult 之后可用）
     */
    fun getPendingPhotoPath(): String? = pendingPhotoPath

    /**
     * 返回拍照文件 Uri（在 onActivityResult 之后可用）
     */
    fun getPendingPhotoUri(): Uri? = pendingPhotoUri

    /**
     * 打开系统相机进行拍照
     *
     * - Android 10+：写入 MediaStore，无需存储权限
     * - Android 7~9：通过 FileProvider 创建临时文件
     *
     * @param activity   当前 Activity（用于 startActivityForResult）
     * @param requestCode 请求码（默认 REQ_CAMERA）
     *
     * 拍照结果在 [onActivityResult] 中处理，通过 [getPendingPhotoPath] 获取路径。
     */
    @JvmStatic
    @JvmOverloads
    fun openCamera(activity: Activity, requestCode: Int = REQ_CAMERA) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // ---------- Android 10+：使用 MediaStore ----------
            openCameraMediaStore(activity, requestCode)
        } else {
            // ---------- Android 7~9：使用 FileProvider ----------
            openCameraFileProvider(activity, requestCode)
        }
    }

    /** Android 10+ 通过 MediaStore 拍照 */
    private fun openCameraMediaStore(activity: Activity, requestCode: Int) {
        val fileName = generateFileName()
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + File.separator + "青柚校园"
            )
        }
        val uri: Uri = activity.contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
        ) ?: throw RuntimeException("无法创建 MediaStore 图片记录")

        pendingPhotoUri = uri
        pendingPhotoPath = getAbsolutePathFromUri(activity, uri)

        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, uri)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        activity.startActivityForResult(intent, requestCode)
    }

    /** Android 7~9 通过 FileProvider 拍照 */
    private fun openCameraFileProvider(activity: Activity, requestCode: Int) {
        val file = createTempImageFile(activity)
        pendingPhotoPath = file.absolutePath

        val uri: Uri = FileProvider.getUriForFile(
            activity,
            getAuthority(activity),
            file
        )

        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        activity.startActivityForResult(intent, requestCode)
    }

    // ================================================================
    //                      openAlbum - 打开相册选图
    // ================================================================

    /**
     * 打开系统相册选择图片
     *
     * 返回结果在 [onActivityResult] 中处理，通过 [getPathFromUri] 获取路径。
     *
     * @param activity    当前 Activity
     * @param requestCode 请求码（默认 REQ_ALBUM）
     */
    @JvmStatic
    @JvmOverloads
    fun openAlbum(activity: Activity, requestCode: Int = REQ_ALBUM) {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activity.startActivityForResult(intent, requestCode)
    }

    // ================================================================
    //                      onActivityResult 回调用
    // ================================================================

    /**
     * 从 onActivityResult 中解析图片路径（相册选图使用）
     *
     * 用法：
     * ```
     * override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
     *     super.onActivityResult(requestCode, resultCode, data)
     *     if (resultCode != RESULT_OK) return
     *     when (requestCode) {
     *         CkwMediaUtil.REQ_CAMERA -> {
     *             val path = CkwMediaUtil.getPendingPhotoPath()
     *             // 更新 UI 显示拍照结果
     *         }
     *         CkwMediaUtil.REQ_ALBUM -> {
     *             val uri = data?.data ?: return
     *             val path = CkwMediaUtil.getPathFromUri(this, uri)
     *             // 更新 UI 显示选图结果
     *         }
     *     }
     * }
     * ```
     */
    @JvmStatic
    fun getPathFromUri(context: Context, uri: Uri): String? {
        return getAbsolutePathFromUri(context, uri)
    }

    // ================================================================
    //                         内部工具方法
    // ================================================================

    /** 生成时间戳文件名 */
    private fun generateFileName(): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        return "IMG_$timestamp.jpg"
    }

    /** 创建临时图片文件（Android 7~9 专用） */
    private fun createTempImageFile(context: Context): File {
        val dir = File(context.filesDir, "images")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, generateFileName())
    }

    /** Uri → 绝对路径 */
    private fun getAbsolutePathFromUri(context: Context, uri: Uri): String? {
        // 优先尝试从 MediaStore 查询路径
        val projection = arrayOf(MediaStore.Images.Media.DATA)
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATA)
                return cursor.getString(idx)
            }
        }
        // 兜底：通过输入流复制到临时文件
        return copyUriToFile(context, uri)?.absolutePath
    }

    /** 兜底方案：将 Uri 内容复制到临时文件并返回 File */
    @JvmStatic
    fun copyUriToFile(context: Context, uri: Uri): File? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val file = createTempImageFile(context)
            FileOutputStream(file).use { output ->
                inputStream.copyTo(output)
            }
            inputStream.close()
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
