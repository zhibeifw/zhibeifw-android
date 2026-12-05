plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// versionName 是版本号 年.月.日（一个版本号只正式发布一次）；versionCode = 版本号去点 + 两位序号，这个版本里每构建一次加一。
// 两端共用仓库根目录的 Version.xcconfig，这里不写数字。
val versionFile = rootDir.parentFile.resolve("Version.xcconfig")
val versionProps = versionFile.readLines()
    .map { it.substringBefore("//").trim() }
    .filter { "=" in it }
    .associate { it.substringBefore("=").trim() to it.substringAfter("=").trim() }
val appVersionName =
    versionProps["MARKETING_VERSION"] ?: error("Version.xcconfig 缺 MARKETING_VERSION")
val appVersionCode = versionProps["CURRENT_PROJECT_VERSION"]?.toIntOrNull()
    ?: error("Version.xcconfig 缺 CURRENT_PROJECT_VERSION")
val playApplicationId = "zhibeifw.app"
// 构建号必须是“版本号去点 + 两位序号（01 起）”，对不上就不让打包，免得两个数字改了一个忘了另一个
check(
    Regex("""\d{4}\.\d{2}\.\d{2}""").matches(appVersionName) &&
            Regex(appVersionName.replace(".", "") + """(0[1-9]|[1-9]\d)""").matches(appVersionCode.toString())
) {
    "Version.xcconfig 里的版本号 $appVersionName 和构建号 $appVersionCode 对不上"
}

// 正式签名：原生版自己的一把（以后不再换）。密钥放在项目外，路径和口令写在用户目录的
// ~/.gradle/gradle.properties（ZBFW_UPLOAD_STORE_FILE 等四项），不写进项目里的任何文件。
fun signingProp(name: String): String? = providers.gradleProperty(name).orNull

abstract class GenerateShortcuts : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val template: RegularFileProperty

    @get:Input
    abstract val applicationId: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val shortcuts = outputDirectory.file("xml/shortcuts.xml").get().asFile
        shortcuts.parentFile.mkdirs()
        shortcuts.writeText(template.get().asFile.readText().replace("@APPLICATION_ID@", applicationId.get()))
    }
}

android {
    namespace = "com.zhibeifw.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.zhibeifw.app"
        // Android 10 起系统才支持 TLS 1.3（服务器只接受 TLS 1.3）
        minSdk = 29
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "com.zhibeifw.app.RegressionTestRunner"
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("site") { dimension = "distribution"; isDefault = true }
        create("play") {
            dimension = "distribution"
            applicationId = playApplicationId
            buildConfigField("String", "PLAY_APPLICATION_ID", "\"$playApplicationId\"")
        }
    }

    signingConfigs {
        val storePath = signingProp("ZBFW_UPLOAD_STORE_FILE")
        if (storePath != null) {
            create("release") {
                storeFile = file(storePath)
                storePassword = signingProp("ZBFW_UPLOAD_STORE_PASSWORD")
                keyAlias = signingProp("ZBFW_UPLOAD_KEY_ALIAS")
                keyPassword = signingProp("ZBFW_UPLOAD_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // 调试版与两个渠道的正式版可以并存。
            applicationIdSuffix = ".dev"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions { unitTests.isReturnDefaultValues = true }
}

androidComponents {
    onVariants { variant ->
        val variantName = variant.name
        val generateShortcuts = tasks.register<GenerateShortcuts>("generate${variantName.replaceFirstChar { it.uppercaseChar() }}Shortcuts") {
            template.set(layout.projectDirectory.file("src/main/shortcuts.xml.template"))
            applicationId.set(variant.applicationId)
            outputDirectory.set(layout.buildDirectory.dir("generated/shortcuts/$variantName"))
        }
        variant.sources.res?.addGeneratedSourceDirectory(generateShortcuts, GenerateShortcuts::outputDirectory)
    }
}

// 单元测试读仓库根目录 doc/test-vectors 里两端共用的测试数据：数据变了测试要重跑
tasks.withType<Test>().configureEach {
    inputs.dir(rootDir.parentFile.resolve("doc/test-vectors")).withPropertyName("testVectors")
}

dependencies {
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material3)
    implementation(libs.tv.material)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.datastore.preferences)
    implementation(libs.browser)
    // 桌面小组件（谷歌官方 Jetpack Glance）
    implementation(libs.glance.appwidget)
    // 后台定时取目录、更新小组件（谷歌官方 Jetpack WorkManager）
    implementation(libs.work.runtime)
    implementation(libs.splashscreen)
    implementation(libs.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
