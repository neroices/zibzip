import java.util.Properties
import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.detekt)
}

val baseVersion = "0.2.3-alpha"
val pinnedNdkVersion = "30.0.16248370"
val releaseAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64")

val gitCommitCount: Int = runCatching {
    providers.exec {
        commandLine("git", "rev-list", "--count", "HEAD")
    }.standardOutput.asText.get().trim().toInt()
}.getOrElse { 1 }

val gitExactTag: String? = runCatching {
    providers.exec {
        commandLine("git", "tag", "--points-at", "HEAD")
    }.standardOutput.asText.get()
        .lineSequence()
        .map { it.trim() }
        .firstOrNull { it.startsWith("v") }
        ?.removePrefix("v")
        ?.takeIf { it.isNotEmpty() }
}.getOrNull()

// AGP applies splits.abi globally across variants, so enable it only when a release task runs.
val enableAbiSplits = gradle.startParameter.taskNames.any {
    it.contains("release", ignoreCase = true)
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.layout.projectDirectory.file("local.properties").asFile
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}

val resolvedNdkDir: String? = (
    project.findProperty("ndk.dir") as? String
        ?: providers.environmentVariable("ANDROID_NDK_HOME").orNull
        ?: localProperties.getProperty("ndk.dir")
        ?: "/opt/android-ndk".takeIf { file(it).exists() }
    )?.takeIf { !it.isBlank() }

val sdkDirFromEnvOrLocal: String? =
    providers.environmentVariable("ANDROID_HOME").orNull
        ?: providers.environmentVariable("ANDROID_SDK_ROOT").orNull
        ?: localProperties.getProperty("sdk.dir")

val cargoNdkHome: String = resolvedNdkDir
    ?: sdkDirFromEnvOrLocal?.let { "$it/ndk/$pinnedNdkVersion" }
    ?: "/opt/android-ndk"

val cargoBinPath = File(System.getProperty("user.home"), ".cargo/bin").absolutePath
val cargoEnvPath = "$cargoBinPath:" + (providers.environmentVariable("PATH").orNull ?: "")

@DisableCachingByDefault(because = "Delegates incremental compilation to Cargo")
abstract class CargoNdkTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val cargoToml: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val cargoLock: RegularFileProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val rustSrcDir: DirectoryProperty

    @get:Input
    abstract val abis: ListProperty<String>

    @get:Input
    abstract val ndkHome: Property<String>

    @get:Input
    abstract val cargoPath: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun build() {
        val workDir = cargoToml.get().asFile.parentFile
        val outPath = outputDir.get().asFile.absolutePath
        val targetArgs = abis.get().flatMap { listOf("-t", it) }
        execOperations.exec {
            workingDir = workDir
            environment("ANDROID_NDK_HOME", ndkHome.get())
            environment("PATH", cargoPath.get())
            commandLine(listOf("cargo", "ndk") + targetArgs + listOf("-o", outPath, "build", "--release"))
        }
    }
}

val cargoNdkDebug = tasks.register<CargoNdkTask>("cargoNdkDebug") {
    description = "Compile Rust native library for debug (arm64-v8a)"
    group = "build"
    cargoToml.set(rootProject.layout.projectDirectory.file("rust/Cargo.toml"))
    cargoLock.set(rootProject.layout.projectDirectory.file("rust/Cargo.lock"))
    rustSrcDir.set(rootProject.layout.projectDirectory.dir("rust/src"))
    abis.set(listOf("arm64-v8a"))
    ndkHome.set(cargoNdkHome)
    cargoPath.set(cargoEnvPath)
    outputDir.set(layout.buildDirectory.dir("generated/jniLibs/debug"))
}

val cargoNdkBuild = tasks.register<CargoNdkTask>("cargoNdkBuild") {
    description = "Compile Rust native library for all release ABIs via cargo-ndk"
    group = "build"
    cargoToml.set(rootProject.layout.projectDirectory.file("rust/Cargo.toml"))
    cargoLock.set(rootProject.layout.projectDirectory.file("rust/Cargo.lock"))
    rustSrcDir.set(rootProject.layout.projectDirectory.dir("rust/src"))
    abis.set(releaseAbis)
    ndkHome.set(cargoNdkHome)
    cargoPath.set(cargoEnvPath)
    outputDir.set(layout.buildDirectory.dir("generated/jniLibs/release"))
}

abstract class CopyLicenseAssetTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val licenseFile: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val out = outputDir.get().asFile
        out.deleteRecursively()
        out.mkdirs()
        licenseFile.get().asFile.copyTo(out.resolve("LICENSE"))
    }
}

val copyLicenseAssets = tasks.register<CopyLicenseAssetTask>("copyLicenseAssets") {
    description = "Bundle root LICENSE as an Android asset"
    group = "build"
    licenseFile.set(rootProject.layout.projectDirectory.file("LICENSE"))
    outputDir.set(layout.buildDirectory.dir("generated/assets/license"))
}

var hasReleaseKeystore = false

android {
    namespace = "dev.neroices.zibzip"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    if (resolvedNdkDir != null) {
        ndkPath = resolvedNdkDir
    }
    ndkVersion = pinnedNdkVersion

    defaultConfig {
        applicationId = "dev.neroices.zibzip"
        minSdk = 30
        targetSdk = 36
        versionCode = gitCommitCount * 10
        versionName = gitExactTag ?: "$baseVersion+$gitCommitCount"
    }

    signingConfigs {
        create("release") {
            val storeFilePath = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull
                ?: localProperties.getProperty("release.storeFile")
                ?: localProperties.getProperty("storeFile")
                ?: localProperties.getProperty("keystore.path")
                ?: localProperties.getProperty("keystore.file")
            val storePass = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull
                ?: localProperties.getProperty("release.storePassword")
                ?: localProperties.getProperty("storePassword")
                ?: localProperties.getProperty("keystore.password")
            val kAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull
                ?: localProperties.getProperty("release.keyAlias")
                ?: localProperties.getProperty("keyAlias")
                ?: localProperties.getProperty("keystore.alias")
            val kPass = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull
                ?: localProperties.getProperty("release.keyPassword")
                ?: localProperties.getProperty("keyPassword")
                ?: localProperties.getProperty("keystore.keyPassword")
                ?: storePass

            if (!storeFilePath.isNullOrBlank() && !storePass.isNullOrBlank() && !kAlias.isNullOrBlank()) {
                val candidate = file(storeFilePath)
                val resolvedFile = if (candidate.isAbsolute) {
                    candidate
                } else {
                    rootProject.layout.projectDirectory.file(storeFilePath).asFile
                }
                if (resolvedFile.exists()) {
                    storeFile = resolvedFile
                    storePassword = storePass
                    keyAlias = kAlias
                    keyPassword = kPass
                    hasReleaseKeystore = true
                }
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            if (!enableAbiSplits) {
                ndk {
                    abiFilters += "arm64-v8a"
                }
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (!enableAbiSplits) {
                ndk {
                    abiFilters += releaseAbis
                }
            }
            signingConfig = if (hasReleaseKeystore) signingConfigs.getByName("release") else null
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }

    androidResources {
        generateLocaleConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        abortOnError = true
        checkDependencies = true
        warning += "MissingTranslation"
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/INDEX.LIST",
            )
        }
        jniLibs {
            excludes += setOf(
                "**/libsevenz_rust2*.so",
            )
        }
    }

    splits {
        abi {
            isEnable = enableAbiSplits
            reset()
            include(*releaseAbis.toTypedArray())
            isUniversalApk = true
        }
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

val isCiEnv = providers.environmentVariable("CI").orNull == "true"

// Map each ABI to a distinct integer code so 64-bit APKs outrank 32-bit splits.
val abiCodes = mapOf("armeabi-v7a" to 1, "arm64-v8a" to 2, "x86_64" to 3)
androidComponents {
    onVariants { variant ->
        val isReleaseVariant = variant.buildType == "release"
        val cargoTask = if (isReleaseVariant) cargoNdkBuild else cargoNdkDebug
        variant.sources.jniLibs?.addGeneratedSourceDirectory(cargoTask, CargoNdkTask::outputDir)
        variant.sources.assets?.addGeneratedSourceDirectory(copyLicenseAssets, CopyLicenseAssetTask::outputDir)

        variant.outputs.forEach { output ->
            val abi = output.filters.find {
                it.filterType == com.android.build.api.variant.FilterConfiguration.FilterType.ABI
            }?.identifier
            if (isReleaseVariant) {
                output.versionCode.set((gitCommitCount * 10) + (abi?.let { abiCodes[it] ?: 0 } ?: 0))
            } else {
                output.versionCode.set((gitCommitCount * 10) + (abi?.let { abiCodes[it] ?: 0 } ?: 2))
            }
        }
    }
}

tasks.matching { it.name == "packageRelease" || it.name == "bundleRelease" }.configureEach {
    val ci = isCiEnv
    val hasKeystore = hasReleaseKeystore
    doFirst {
        if (ci && !hasKeystore) {
            throw GradleException("Release keystore is required for CI release builds")
        }
    }
}

dependencies {
    // AndroidX / Jetpack
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.sora.editor)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Kotlin
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)

    // Code analysis
    detektPlugins(libs.detekt.formatting)
}

detekt {
    buildUponDefaultConfig = true
    allRules = false
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
}

tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
    reports {
        html.required.set(true)
        sarif.required.set(true)
        checkstyle.required.set(true)
    }
}

val rustDir = rootProject.layout.projectDirectory.dir("rust")

tasks.register<Exec>("cargoBuildHost") {
    description = "Compile Rust native library for host desktop JVM unit tests"
    group = "build"
    workingDir = rustDir.asFile
    inputs.file(rustDir.file("Cargo.toml")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(rustDir.file("Cargo.lock")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rustDir.dir("src")).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.file(rustDir.file("target/release/${System.mapLibraryName("zibzip")}"))
    environment("PATH", cargoEnvPath)
    commandLine("cargo", "build", "--release")
}

tasks.withType<Test>().configureEach {
    dependsOn("cargoBuildHost")
}

tasks.register("cargoBuild") {
    description = "Alias to compile all release ABIs via cargo-ndk"
    group = "build"
    dependsOn(cargoNdkBuild)
}
