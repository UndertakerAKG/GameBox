import java.io.File
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
  if (keystorePropsFile.exists()) {
    keystorePropsFile.inputStream().use { load(it) }
  }
}

android {
  namespace = "com.watersort.game"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.watersort.game"
    minSdk = 24
    targetSdk = 36
    versionCode = 13
    versionName = "2.8.0"
  }

  signingConfigs {
    create("release") {
      val sf = keystoreProps.getProperty("storeFile")
      if (!sf.isNullOrBlank() && File(sf).exists()) {
        storeFile = File(sf)
        storePassword = keystoreProps.getProperty("storePassword")
        keyAlias = keystoreProps.getProperty("keyAlias")
        keyPassword = keystoreProps.getProperty("keyPassword")
      }
    }
  }

  buildTypes {
    release {
      isDebuggable = false
      // Keep isMinifyEnabled = false so all Compose / Material 3 / :plugin-api symbols stay intact
      // for dynamically loaded native Kotlin/Compose `.gbplugin` games!
      isMinifyEnabled = false
      isShrinkResources = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      val releaseSigning = signingConfigs.getByName("release")
      if (releaseSigning.storeFile != null) {
        signingConfig = releaseSigning
      }
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  testOptions {
    unitTests.all {
      it.jvmArgs("-Dfile.encoding=UTF-8", "-Dsun.jnu.encoding=UTF-8")
    }
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  lint {
    checkReleaseBuilds = false
    abortOnError = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

dependencies {
  implementation(project(":plugin-api"))

  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)

  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)

  // Local tests
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
}

/**
 * Exports the signed Release APK with standardized name `GameBox-<versionName>.apk`.
 */
tasks.register("exportReleaseApk") {
  group = "gamebox"
  description = "Assemble signed Release APK and copy to GameBox-<versionName>.apk"
  dependsOn("assembleRelease")
  doLast {
    val ver = android.defaultConfig.versionName ?: "1.0.0"
    val relDir = layout.buildDirectory.dir("outputs/apk/release").get().asFile
    val srcApk = File(relDir, "app-release.apk")
    require(srcApk.exists()) { "Signed release APK not found at $srcApk" }
    val namedApk = File(relDir, "GameBox-$ver.apk")
    srcApk.copyTo(namedApk, overwrite = true)
    println("Exported signed Release APK: ${namedApk.absolutePath} (${namedApk.length()} bytes)")
  }
}
