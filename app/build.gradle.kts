import java.security.MessageDigest
import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

// Model Auto-Cutout (U2Net-p, Apache 2.0) diunduh sekali saat build, lalu ikut di dalam APK.
val cutoutModel = file("src/main/assets/u2netp.onnx")
if (!cutoutModel.exists()) {
  cutoutModel.parentFile.mkdirs()
  val bytes = uri("https://github.com/danielgatis/rembg/releases/download/v0.0.0/u2netp.onnx")
    .toURL().readBytes()
  val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
    .joinToString("") { "%02x".format(it) }
  check(hash == "309c8469258dda742793dce0ebea8e6dd393174f89934733ecc8b14c76f4ddd8") {
    "Checksum u2netp.onnx tidak cocok"
  }
  cutoutModel.writeBytes(bytes)
}

// Model Auto-Subtitle (whisper base, MIT), diunduh sekali saat build.
val whisperModel = file("src/main/assets/ggml-base.bin")
if (!whisperModel.exists()) {
  whisperModel.parentFile.mkdirs()
  val bytes = uri("https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin")
    .toURL().readBytes()
  val hash = MessageDigest.getInstance("SHA-1").digest(bytes)
    .joinToString("") { "%02x".format(it) }
  check(hash == "465707469ff3a37a2b9b8d8f89f2f99de7299dac") { "Checksum ggml-base.bin tidak cocok" }
  whisperModel.writeBytes(bytes)
}

// Model fonem untuk lip-sync F/V dan M (PocketSphinx en-us, BSD), diunduh sekali saat build.
mapOf(
  "en-us/feat.params" to "c982c5f75e2a30c34d2c9ef1f6b129a5a00e67e3e927565076b58664cc2404c9",
  "en-us/mdef" to "2360f9a86889c1cfee8bd618a0269387911e5fb2920a594f506b18b8c79683b0",
  "en-us/means" to "832019e32cac12eb318964f96f469034acb12d0348eeddc3831831a100cb4dd4",
  "en-us/noisedict" to "7295b07df2c204c4f87c6782b6be1a3859d7006d4e3864181c955d6dab105a33",
  "en-us/sendump" to "8c9564c0d5bef69ca9d9bf1014abe162f071644cf02cf1fa8a483c3dc165a7a8",
  "en-us/transition_matrices" to "c1f7f28ea43177be734be1f88bd7f1b9a853d0e660f8599c67c6eaeca8bb539a",
  "en-us/variances" to "b00d696f85e96834fc10f8e5f06428d8c4db6bffdbe5845b6f69bf6efbc48fa5",
  "en-us-phone.lm.bin" to "c57e0fa4191b096b1279cfe3a77927f52568fdecfc6624ddb5cec9527c763a54",
).forEach { (path, sha256) ->
  val target = file("src/main/assets/phones/${path.substringAfter('/')}")
  if (!target.exists()) {
    target.parentFile.mkdirs()
    val bytes = uri("https://raw.githubusercontent.com/cmusphinx/pocketsphinx/v5.0.3/model/en-us/$path")
      .toURL().readBytes()
    val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
      .joinToString("") { "%02x".format(it) }
    check(hash == sha256) { "Checksum $path tidak cocok" }
    target.writeBytes(bytes)
  }
}

android {
  namespace = "com.example"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.aistudio.kocakrig.tkmvbx"
    minSdk = 24
    targetSdk = 37
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  // Satu APK per ABI ARM; x86 dan x86_64 tidak dibangun
  splits {
    abi {
      isEnable = true
      reset()
      include("arm64-v8a", "armeabi-v7a")
      isUniversalApk = false
    }
  }
  externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt") } }
  // OpenCV dan FFmpeg sama-sama membawa libc++_shared.so
  packaging { jniLibs { pickFirsts += "**/libc++_shared.so" } }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation("androidx.graphics:graphics-core:1.0.4")
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  // FFmpeg (fork komunitas ffmpeg-kit, LGPL). Hanya arm64-v8a & x86_64.
  implementation("dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.7")
  implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")
  implementation("org.opencv:opencv:4.13.0")
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}

// Tampilkan error kompilasi sebagai anotasi di halaman GitHub Actions
gradle.taskGraph.whenReady {
  allTasks.forEach { task ->
    task.logging.addStandardErrorListener { text ->
      if (text.startsWith("e: ")) println("::error::" + text.toString().trim())
    }
  }
}

// Tampilkan penyebab build gagal (termasuk CMake/NDK) sebagai anotasi GitHub Actions
@Suppress("DEPRECATION")
gradle.buildFinished {
  val error = failure ?: return@buildFinished
  val text = generateSequence<Throwable>(error) { it.cause }.mapNotNull { it.message }.joinToString("\n")
  val lines = text.lines()
  val important = lines.filter { Regex("error[: ]|CMake Error|FAILED|undefined", RegexOption.IGNORE_CASE).containsMatchIn(it) }
  val message = (important.take(15).ifEmpty { lines.takeLast(15) }).joinToString("%0A") { it.take(220) }
  println("::error::" + message)
}
