package com.watersort.game.ota

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.engine.AppThemeStyle
import com.watersort.game.hub.AdaptiveWindowInfo
import com.watersort.game.hub.GameVisualThemeCatalog
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.importer.GameRuntimeType
import com.watersort.game.ui.theme.paletteFor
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
        assertEquals("v3.2.0", rel!!.tagName)
        assertEquals("GameBox-3.2.0.apk", rel.apkName)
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

    @Test
    fun `adaptive window metrics tune accurately for Find X8 Ultra and 12_1 inch 7by5 Pad`() {
        // OPPO Find X8 Ultra Portrait (~411x905 dp at 3.5x QHD+)
        val x8Port = AdaptiveWindowInfo(
            isTablet = false, isLandscape = false,
            screenWidthDp = 411, screenHeightDp = 905, sizeTier = ControlSizeTier.LARGE
        )
        assertTrue(x8Port.isTallPhone)
        assertEquals(2, x8Port.hubGridColumns)
        assertEquals(5.dp, x8Port.gameHorizontalPadding)
        assertTrue(x8Port.bottomErgonomicPadding <= 8.dp)

        // OPPO Find X8 Ultra Landscape (~905x411 dp)
        val x8Land = AdaptiveWindowInfo(
            isTablet = false, isLandscape = true,
            screenWidthDp = 905, screenHeightDp = 411, sizeTier = ControlSizeTier.EXTRA_LARGE
        )
        assertTrue(x8Land.isCompactPhoneLandscape)
        assertEquals(4, x8Land.hubGridColumns)
        assertTrue(x8Land.dpadKeyHeight <= 60.dp)
        assertTrue(x8Land.twoPaneBoardWeight >= 1.70f)

        // OPPO Pad Air 6 12.1" 7:5 Landscape (~1400x990 dp at 2.0x)
        val padLand = AdaptiveWindowInfo(
            isTablet = true, isLandscape = true,
            screenWidthDp = 1400, screenHeightDp = 990, sizeTier = ControlSizeTier.LARGE
        )
        assertTrue(padLand.isLargeTablet)
        assertTrue(padLand.isSquarishTablet)
        assertTrue(padLand.useTabletNavRail)
        assertEquals(4, padLand.hubGridColumns)
        assertEquals(1.85f, padLand.twoPaneBoardWeight, 0.01f)

        // OPPO Pad Air 6 12.1" 7:5 Portrait (~990x1400 dp)
        val padPort = AdaptiveWindowInfo(
            isTablet = true, isLandscape = false,
            screenWidthDp = 990, screenHeightDp = 1400, sizeTier = ControlSizeTier.LARGE
        )
        assertTrue(padPort.isLargeTablet)
        assertEquals(3, padPort.hubGridColumns)
        assertTrue(padPort.maxControlsWidth != Dp.Unspecified && padPort.maxControlsWidth <= 560.dp)

        // All 14 built-in games must have distinct bespoke visual themes!
        val darkPalette = paletteFor(AppThemeStyle.STARRY_NIGHT)
        val patterns = MiniGameCatalog.allGames.map {
            GameVisualThemeCatalog.styleFor(it, darkPalette).pattern
        }.toSet()
        assertEquals("Every built-in game should have its own distinct visual pattern", 14, patterns.size)
    }
}
