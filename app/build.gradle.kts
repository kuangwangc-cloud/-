plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    id("kotlin-kapt")  // KAPT 注解处理器（Glide / Room / PermissionsDispatcher 必需）
}

android {
    namespace = "com.example.qingyoucampus"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.qingyoucampus"
        minSdk = 24
        targetSdk = 33
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true       // Jetpack Compose 支持
        viewBinding = true   // ViewBinding 布局绑定
    }
}

dependencies {

    // ════════════════════════════════════════════════════════════════
    // 📦 AndroidX 核心库
    //    KTX 扩展 / 生命周期 / Activity — 沉浸式状态栏通过 WindowInsets
    //    API 实现（core-ktx 提供 ViewCompat/WindowInsetsCompat）
    // ════════════════════════════════════════════════════════════════
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // ════════════════════════════════════════════════════════════════
    // 🎨 美化 · Jetpack Compose + Material Design
    //    Compose BOM 统管 UI/Material3 版本，避免碎片化冲突
    //    material (非Compose) 提供 CoordinatorLayout/BottomNavigation 等经典组件
    //    CircleImageView 提供圆形头像裁剪
    //    SwipeRefreshLayout 提供下拉刷新交互
    // ════════════════════════════════════════════════════════════════
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.material)
    implementation(libs.circleimageview)
    implementation(libs.androidx.swiperefreshlayout)

    // ════════════════════════════════════════════════════════════════
    // 🌐 网络 · Retrofit2 + OkHttp
    //    Retrofit2 负责 REST API 请求封装
    //    converter-gson 自动 JSON ↔ Kotlin data class 序列化
    //    logging-interceptor 仅 Debug 模式下打印请求/响应日志
    // ════════════════════════════════════════════════════════════════
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    debugImplementation(libs.okhttp.logging.interceptor)

    // ════════════════════════════════════════════════════════════════
    // 🖼️ 多媒体 · Glide 图片加载 + AndroidX Media
    //    Glide 负责网络图片/本地图片的加载、缓存、占位图
    //    compiler 通过 KAPT 生成 GlideModule / RequestBuilder
    //    AndroidX Media 提供 MediaSessionCompat 多媒体播放能力
    // ════════════════════════════════════════════════════════════════
    implementation(libs.glide)
    kapt(libs.glide.compiler)
    implementation(libs.androidx.media)

    // ════════════════════════════════════════════════════════════════
    // 📊 图表 · MPAndroidChart
    //    唯一来源 JitPack（v3.1.0 预构建稳定发行版，非源码快照）
    //    提供折线图/柱状图/饼图/雷达图等统计可视化
    // ════════════════════════════════════════════════════════════════
    implementation(libs.mpandroidchart)

    // ════════════════════════════════════════════════════════════════
    // 🎞️ ViewPager2 · 资讯轮播头条
    //    替代旧版 ViewPager，基于 RecyclerView 实现
    //    支持垂直/水平滑动、自动轮播、页面指示器
    // ════════════════════════════════════════════════════════════════
    implementation(libs.androidx.viewpager2)

    // ════════════════════════════════════════════════════════════════
    // 🗄️ 数据库 · Room
    //    runtime 提供 @Entity/@Dao/@Database 注解及 SQLite 抽象层
    //    ktx 提供 Flow/协程扩展（如 Flow<List<T>> 观察数据变化）
    //    compiler 通过 KAPT 生成 Dao_Impl / Database_Impl 实现类
    // ════════════════════════════════════════════════════════════════
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    kapt(libs.androidx.room.compiler)

    // ════════════════════════════════════════════════════════════════
    // 🔐 动态权限 · PermissionsDispatcher（已注释：版本 4.9.2 在阿里云镜像不可用）
    //    当前项目未实际使用 @RuntimePermissions / @NeedsPermission 注解
    //    若后续需要请升级到 5.x 或改用 JitPack 源
    // ════════════════════════════════════════════════════════════════
    // implementation(libs.permissionsdispatcher)
    // kapt(libs.permissionsdispatcher.processor)

    // ════════════════════════════════════════════════════════════════
    // 🧪 测试
    // ════════════════════════════════════════════════════════════════
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
