import java.io.File
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

plugins {
  alias(libs.plugins.android.library)
  alias(libs.plugins.compose.compiler)
}

android {
  namespace = "com.gamebox.plugin.spaceshooter"
  compileSdk = 36

  defaultConfig {
    minSdk = 24
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
  }
}

dependencies {
  // compileOnly ensures the plugin DEX contains ONLY this plugin's own classes,
  // delegating Plugin API, Compose runtime, Material 3, and Kotlin stdlib to the GameBox host!
  compileOnly(project(":plugin-api"))
  val composeBom = platform(libs.androidx.compose.bom)
  compileOnly(composeBom)
  compileOnly(libs.androidx.compose.ui)
  compileOnly(libs.androidx.compose.material3)
}

/**
 * Compiles this native Kotlin/Compose plugin into a standalone ~25 KB `.gbplugin` package
 * (`plugin.json` + `classes.dex`) ready to be dynamically imported into GameBox without reinstalling!
 */
tasks.register("packagePlugin") {
  group = "gamebox"
  description = "Compile & package Space Shooter as a standalone native Kotlin/Compose .gbplugin"
  dependsOn("compileDebugKotlin")

  doLast {
    val classesDir = layout.buildDirectory
      .dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")
      .get().asFile
    val classFiles = classesDir.walkTopDown().filter { it.isFile && it.extension == "class" }.toList()
    require(classFiles.isNotEmpty()) { "No compiled plugin .class files found under $classesDir" }

    val localPropsFile = File(rootProject.projectDir, "local.properties")
    val props = Properties()
    if (localPropsFile.exists()) {
      localPropsFile.inputStream().use { props.load(it) }
    }
    val sdkPath = props.getProperty("sdk.dir")
      ?: System.getenv("ANDROID_HOME")
      ?: System.getenv("ANDROID_SDK_ROOT")
      ?: error("Android SDK path not found in local.properties or ANDROID_HOME")
    val sdkDir = File(sdkPath)
    val buildToolsDir = File(sdkDir, "build-tools")
      .listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.name }?.firstOrNull()
      ?: error("No Android build-tools directory found under $sdkDir")
    val isWin = System.getProperty("os.name").lowercase().contains("win")
    val d8Exe = File(buildToolsDir, if (isWin) "d8.bat" else "d8")
    require(d8Exe.exists()) { "d8 tool not found at $d8Exe" }

    val androidJar = File(sdkDir, "platforms/android-36/android.jar")

    val dexOutDir = layout.buildDirectory.dir("outputs/plugin/dex").get().asFile
    dexOutDir.deleteRecursively()
    dexOutDir.mkdirs()

    val cmd = mutableListOf(
      d8Exe.absolutePath,
      "--min-api", "24",
      "--output", dexOutDir.absolutePath
    )
    if (androidJar.exists()) {
      cmd.add("--lib")
      cmd.add(androidJar.absolutePath)
    }
    classFiles.forEach { cmd.add(it.absolutePath) }

    val proc = ProcessBuilder(cmd)
      .redirectErrorStream(true)
      .start()
    val output = proc.inputStream.bufferedReader().readText()
    val exit = proc.waitFor()
    if (exit != 0) {
      error("d8 failed (exit=$exit):\n$output")
    }

    val dexFile = File(dexOutDir, "classes.dex")
    require(dexFile.exists()) { "d8 succeeded but classes.dex not found in $dexOutDir" }

    val pluginJson = """
      {
        "id": "space_shooter_native",
        "title": "星际战机",
        "subtitle": "纯原生 Kotlin 插件 · 弹幕空战",
        "version": "1.0.0",
        "iconEmoji": "🚀",
        "category": "arcade",
        "runtimeType": "native_dex",
        "entryClass": "com.gamebox.plugin.spaceshooter.SpaceShooterPlugin",
        "dexFile": "classes.dex",
        "minApiVersion": 1,
        "accentStart": "#6366F1",
        "accentEnd": "#EC4899",
        "rules": [
          { "icon": "👆", "title": "滑动或大按键驾机", "description": "手指在战场左右滑动，或按住底部适老化大按键移动战机，主炮全自动发射激光！" },
          { "icon": "⚡", "title": "收集能量强化火力", "description": "击毁敌机会掉落「三发散射」「护盾回血」「全屏电磁脉冲」三种能量球。" },
          { "icon": "👾", "title": "迎战星际 Boss", "description": "每 3 波会出现巨型星际母舰，击破即可获得高额加分并晋级下一星域！" }
        ],
        "tips": [
          "连续吃到火力道具可升级至三发宽幅散射激光，清怪效率翻倍！",
          "退出时自动保存当前波次与分数，下次可弹窗续玩。"
        ]
      }
    """.trimIndent()

    val pluginOutFile = layout.buildDirectory.file("outputs/plugin/SpaceShooter-v1.0.0.gbplugin").get().asFile
    pluginOutFile.parentFile.mkdirs()

    ZipOutputStream(pluginOutFile.outputStream()).use { zos ->
      zos.putNextEntry(ZipEntry("plugin.json"))
      zos.write(pluginJson.toByteArray(Charsets.UTF_8))
      zos.closeEntry()

      zos.putNextEntry(ZipEntry("classes.dex"))
      zos.write(dexFile.readBytes())
      zos.closeEntry()
    }

    // Copy to :app assets for 1-tap built-in sample import
    val assetDest = File(rootProject.projectDir, "app/src/main/assets/sample_games/space_shooter.gbplugin")
    assetDest.parentFile.mkdirs()
    pluginOutFile.copyTo(assetDest, overwrite = true)

    // Copy to external folder for direct user transfer / file-picker import testing
    val externalDest = File(rootProject.projectDir.parentFile, "原生游戏插件/星际战机-SpaceShooter.gbplugin")
    externalDest.parentFile.mkdirs()
    pluginOutFile.copyTo(externalDest, overwrite = true)

    println("Packaged native Kotlin/Compose plugin: ${pluginOutFile.absolutePath} (${pluginOutFile.length()} bytes)")
  }
}
