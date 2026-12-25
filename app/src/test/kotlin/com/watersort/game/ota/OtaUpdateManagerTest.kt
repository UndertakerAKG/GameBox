package com.watersort.game.ota

import com.watersort.game.importer.GameRuntimeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.StandardCharsets

class OtaUpdateManagerTest {

    @Test
    fun `semver comparison handles v prefix and multi-digit segments`() {
        assertTrue(OtaVersionComparator.isNewer("v2.5.0", "2.4.0"))
        assertTrue(OtaVersionComparator.isNewer("v2.10.0", "2.9.9"))
        assertTrue(OtaVersionComparator.isNewer("3.0.0", "v2.99.99"))
        assertFalse(OtaVersionComparator.isNewer("v2.5.0", "2.5.0"))
        assertFalse(OtaVersionComparator.isNewer("2.4.9", "v2.5.0"))
    }

    @Test
    fun `github release parser extracts tag notes and apk asset`() {
        val sampleJson = """
            {
              "tag_name": "v2.6.0",
              "name": "v2.6.0 · 新版本",
              "body": "新增更多小游戏与性能优化",
              "html_url": "https://github.com/UndertakerAKG/GameBox/releases/tag/v2.6.0",
              "assets": [
                {
                  "name": "SpaceShooter.gbplugin",
                  "size": 53090,
                  "browser_download_url": "https://github.com/UndertakerAKG/GameBox/releases/download/v2.6.0/SpaceShooter.gbplugin"
                },
                {
                  "name": "GameBox-v2.6.0.apk",
                  "size": 12980000,
                  "browser_download_url": "https://github.com/UndertakerAKG/GameBox/releases/download/v2.6.0/GameBox-v2.6.0.apk"
                }
              ]
            }
        """.trimIndent()

        val rel = OtaUpdateManager.parseGitHubReleaseJson(sampleJson)
        assertNotNull(rel)
        assertEquals("v2.6.0", rel!!.tagName)
        assertEquals("GameBox-v2.6.0.apk", rel.apkName)
        assertEquals(12980000L, rel.apkSizeBytes)
        assertTrue(rel.apkDownloadUrl.endsWith("GameBox-v2.6.0.apk"))
    }

    @Test
    fun `plugin catalog parser validates repo plugins catalog json`() {
        val catalogFile = File("plugins/catalog.json").takeIf { it.exists() }
            ?: File("../plugins/catalog.json")
        assertTrue("Expected plugins/catalog.json to exist", catalogFile.exists())

        val entries = OtaUpdateManager.parsePluginCatalogJson(
            catalogFile.readText(StandardCharsets.UTF_8)
        )
        assertNotNull(entries)
        assertTrue(entries!!.size >= 3)

        val spaceShooter = entries.find { it.id == "space_shooter_native" }
        assertNotNull(spaceShooter)
        assertEquals(GameRuntimeType.NATIVE_DEX, spaceShooter!!.runtimeType)
        assertEquals("custom_space_shooter_native", spaceShooter.internalGameId)
        assertTrue(spaceShooter.downloadUrl.contains("SpaceShooter-v1.0.0.gbplugin"))
    }

    @Test
    fun `mirror prefix only rewrites github hosts cleanly`() {
        val gh = "https://github.com/UndertakerAKG/GameBox/releases/download/v2.5.0/GameBox.apk"
        assertEquals(
            "https://gh-proxy.com/$gh",
            OtaUpdateManager.applyMirror(gh, "https://gh-proxy.com")
        )
        assertEquals(
            gh,
            OtaUpdateManager.applyMirror(gh, "   ")
        )
        val cdn = "https://cdn.jsdelivr.net/gh/UndertakerAKG/GameBox@main/plugins/catalog.json"
        assertEquals(
            cdn,
            OtaUpdateManager.applyMirror(cdn, "https://gh-proxy.com/")
        )
    }

    @Test
    fun `static ota latest json parses cleanly and prioritizes gitcode domestic direct source`() {
        val manifestFile = File("ota/latest.json").takeIf { it.exists() }
            ?: File("../ota/latest.json")
        assertTrue("Expected ota/latest.json to exist", manifestFile.exists())

        val rel = OtaUpdateManager.parseStaticOtaManifestJson(
            manifestFile.readText(StandardCharsets.UTF_8),
            sourceLabel = "GitCode 国内直连"
        )
        assertNotNull(rel)
        assertEquals("v2.6.1", rel!!.tagName)
        assertTrue(rel.apkDownloadUrl.startsWith("https://gitcode.com/"))
        assertTrue(rel.fallbackApkUrl.startsWith("https://github.com/"))
        assertTrue(rel.extraMirrorPrefixes.isNotEmpty())

        val repoUrls = OtaUpdateManager.buildRepoFileUrls("ota/latest.json")
        assertTrue(repoUrls.first().first.startsWith("https://api.gitcode.com/"))
        assertTrue("jsDelivr CDN should be removed", repoUrls.none { it.first.contains("jsdelivr.net") })
        assertTrue(repoUrls.last().first.contains("raw.githubusercontent.com"))

        val apkUrls = OtaUpdateManager.buildApkDownloadUrls(
            rawDownloadUrl = rel.apkDownloadUrl,
            fallbackApkUrl = rel.fallbackApkUrl,
            extraMirrorPrefixes = rel.extraMirrorPrefixes
        )
        assertTrue(apkUrls.first().first.startsWith("https://gitcode.com/"))
        assertTrue(apkUrls.any { it.first.startsWith("https://gh-proxy.com/") })
        assertTrue(apkUrls.last().first.startsWith("https://github.com/"))
    }
}
