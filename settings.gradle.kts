pluginManagement {
    repositories {
        // ===== 阿里云镜像优先（加速国内下载）=====
        // 阿里云 Google 镜像 —— 加速 Android/GMS/AndroidX 插件
        maven("https://maven.aliyun.com/repository/google") {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        // 阿里云 Gradle 插件镜像 —— 加速 Gradle 官方插件
        maven("https://maven.aliyun.com/repository/gradle-plugin") {
            content {
                includeGroupByRegex("org\\.gradle.*")
                includeGroupByRegex("com\\.gradle.*")
            }
        }

        // ===== 官方仓库（回退源）=====
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    // FAIL_ON_PROJECT_REPOS: 强制所有子模块（如 :app）使用此处声明的仓库
    // 禁止子模块各自声明 repositories {}，避免仓库不一致导致 ModuleVersionNotFoundException
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)

    // repositories 声明顺序决定依赖解析优先级（从上到下依次查找）
    repositories {
        // 1. 阿里云 Maven 公共镜像
        //    覆盖 Maven Central 绝大多数开源库（Retrofit、OkHttp、Gson、Kotlin 标准库等）
        maven("https://maven.aliyun.com/repository/public")

        // 2. 阿里云 Google 镜像
        //    加速 AndroidX、Material Design、Compose BOM 等 Google 官方库下载
        maven("https://maven.aliyun.com/repository/google")

        // 3. 阿里云 Gradle 插件镜像
        //    加速 Gradle 相关依赖（如某些注解处理器依赖的 gradle-api）
        maven("https://maven.aliyun.com/repository/gradle-plugin")

        // 4. Google 官方仓库（回退源）
        //    当阿里云镜像同步延迟时，回退到官方源拉取最新版本
        google()

        // 5. Maven Central 官方仓库（回退源）
        //    绝大多数开源库的主仓库，如 com.squareup.*、com.google.code.gson 等
        mavenCentral()

        // 6. JitPack.io（必须保留）
        //    适配以下仅发布于 JitPack 的第三方库：
        //    - MPAndroidChart (com.github.PhilJay:MPAndroidChart)
        //    - Glide 注解处理器在 JitPack 的备用渠道
        //    - PermissionsDispatcher 部分版本
        maven("https://jitpack.io")
    }
}

rootProject.name = "CKWApp"
include(":app")
