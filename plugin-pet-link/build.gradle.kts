import java.io.File
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

plugins {
  alias(libs.plugins.android.library)
  alias(libs.plugins.compose.compiler)
}

android {
  namespace = "com.gamebox.plugin.petlink"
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
  // compileOnly keeps the plugin DEX tiny and delegates Plugin API, Compose, Material 3,
  // and Kotlin stdlib to the GameBox host APK (compatible with GameBox v2.4.0+ without reinstalling!).
  compileOnly(project(":plugin-api"))
  val composeBom = platform(libs.androidx.compose.bom)
  compileOnly(composeBom)
  compileOnly(libs.androidx.compose.ui)
  compileOnly(libs.androidx.compose.material3)
}

/**
 * Compiles & packages 宠物连连看 2.5 as a standalone pure-native `.gbplugin` archive
 * (`plugin.json` + `classes.dex` + 45 original PNG sprites + 3 original SWF audio files),
 * ready for 1-click Online Plugin Store install OR direct local file import with zero reinstall!
 */
tasks.register("packagePlugin") {
  group = "gamebox"
  description = "Compile & package Pet Link 2.5 as a standalone native Kotlin/Compose .gbplugin"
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

    val androidJar = File(sdkDir, "platforms")
      .listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.name }
      ?.map { File(it, "android.jar") }?.firstOrNull { it.exists() }

    val dexOutDir = layout.buildDirectory.dir("outputs/plugin/dex").get().asFile
    dexOutDir.deleteRecursively()
    dexOutDir.mkdirs()

    val cmd = mutableListOf(
      d8Exe.absolutePath,
      "--min-api", "24",
      "--output", dexOutDir.absolutePath
    )
    if (androidJar != null && androidJar.exists()) {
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

    val assetsRoot = File(rootProject.projectDir, "app/src/main/assets/games/petlink")
    val petsDir = File(assetsRoot, "pets")
    val soundsDir = File(assetsRoot, "sounds")
    val petFiles = petsDir.listFiles()?.filter { it.isFile && it.extension == "png" }?.sortedBy { it.name }
      ?: error("Original pet PNGs not found in $petsDir")
    val soundFiles = soundsDir.listFiles()?.filter { it.isFile }?.sortedBy { it.name }
      ?: error("Original sound files not found in $soundsDir")
    require(petFiles.size == 45) { "Expected 45 pet PNGs, found ${petFiles.size}" }
    require(soundFiles.size == 3) { "Expected 3 sound files, found ${soundFiles.size}" }

    val pluginJson = """
      {
        "id": "pet_link_25_native",
        "title": "宠物连连看 2.5",
        "subtitle": "原生插件 · 4399全原版素材 · 50关可存档",
        "version": "1.1.0",
        "iconEmoji": "🐾",
        "category": "puzzle",
        "runtimeType": "native_dex",
        "entryClass": "com.gamebox.plugin.petlink.PetLink25Plugin",
        "dexFile": "classes.dex",
        "minApiVersion": 1,
        "accentStart": "#4ADE80",
        "accentEnd": "#16A34A",
        "rules": [
          { "icon": "🐾", "title": "100% 原版宠物与音效", "description": "内置 4399 原版全部 45 张无损卡通宠物图块与原声点击、消除、通关音效，纯原生零 WebView！" },
          { "icon": "⚡", "title": "10×14 经典两折连消", "description": "每局 140 只宠物（70 对），两折以内连线消除，+10 分并恢复 +3 秒倒计时！" },
          { "icon": "🧭", "title": "50 关超丰富花样移位", "description": "第 1~9 关 100% 还原原版经典移位；第 10~50 关解锁全 45 只宠物 + 上下/左右聚中、四角扩散、交错横/纵移、左上/右下收拢与极速挑战！" },
          { "icon": "💾", "title": "自动存档与自由选关", "description": "每步自动保存残局进度（关卡、剩余宠物、倒计时、生命与得分），支持弹窗续玩与自由选关。" }
        ],
        "tips": [
          "初始 6 次生命/重排机会，过第 2~4 关 +1 次，过第 5~9 关 +2 次；提示和死局自动重排消耗 1 次生命。",
          "手机竖屏自动切换 10×14 竖排大格更易单手点按，平板 7:5 屏幕 1:1 还原原版 14×10 棋盘！"
        ]
      }
    """.trimIndent()

    val pluginOutFile = layout.buildDirectory.file("outputs/plugin/PetLink25-v1.1.0.gbplugin").get().asFile
    pluginOutFile.parentFile.mkdirs()

    ZipOutputStream(pluginOutFile.outputStream()).use { zos ->
      zos.putNextEntry(ZipEntry("plugin.json"))
      zos.write(pluginJson.toByteArray(Charsets.UTF_8))
      zos.closeEntry()

      zos.putNextEntry(ZipEntry("classes.dex"))
      zos.write(dexFile.readBytes())
      zos.closeEntry()

      for (f in petFiles) {
        zos.putNextEntry(ZipEntry("pets/${f.name}"))
        zos.write(f.readBytes())
        zos.closeEntry()
      }
      for (f in soundFiles) {
        zos.putNextEntry(ZipEntry("sounds/${f.name}"))
        zos.write(f.readBytes())
        zos.closeEntry()
      }
    }

    // Copy to Online Plugin Store packages directory
    val repoPackageDest = File(rootProject.projectDir, "plugins/packages/PetLink25-v1.1.0.gbplugin")
    repoPackageDest.parentFile.mkdirs()
    pluginOutFile.copyTo(repoPackageDest, overwrite = true)

    // Copy to external folder for direct user transfer / file-picker import
    val externalDest = File(rootProject.projectDir.parentFile, "原生游戏插件/宠物连连看2.5-PetLink25-v1.1.0.gbplugin")
    externalDest.parentFile.mkdirs()
    pluginOutFile.copyTo(externalDest, overwrite = true)

    println("Packaged native Pet Link 2.5 plugin: ${pluginOutFile.absolutePath} (${pluginOutFile.length()} bytes)")
  }
}
