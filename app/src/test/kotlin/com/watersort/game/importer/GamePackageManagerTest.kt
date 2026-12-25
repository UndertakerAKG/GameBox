package com.watersort.game.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GamePackageManagerTest {

    private fun createTempRoot(): File = Files.createTempDirectory("gamebox_import_test_").toFile()

    private fun buildZip(entries: Map<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((path, content) in entries) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    @Test
    fun `import single html with embedded manifest parses metadata and rules`() {
        val root = createTempRoot()
        try {
            val mgr = GamePackageManager(root)
            val html = """
                <!DOCTYPE html>
                <html>
                <head>
                  <title>打砖块测试</title>
                  <script type="application/json" id="gamebox-manifest">
                  {
                    "id": "neon_breakout",
                    "title": "霓虹打砖块",
                    "subtitle": "爽快反弹",
                    "version": "1.2.0",
                    "iconEmoji": "🏓",
                    "category": "arcade",
                    "rules": [{"icon":"👆","title":"拖动挡板","description":"接住弹球"}],
                    "tips": ["边缘击球角度更大"]
                  }
                  </script>
                </head>
                <body><canvas></canvas></body>
                </html>
            """.trimIndent()

            val res = mgr.importFromStream(
                ByteArrayInputStream(html.toByteArray(StandardCharsets.UTF_8)),
                "neon_breakout.html"
            )
            assertTrue(res is GameImportResult.Success)
            val ok = res as GameImportResult.Success
            assertFalse(ok.isUpdate)
            assertEquals("custom_neon_breakout", ok.record.id)
            assertEquals("霓虹打砖块", ok.record.title)
            assertEquals("1.2.0", ok.record.version)
            assertEquals(1, ok.record.rules.size)
            assertEquals(1, ok.record.tips.size)

            val listed = mgr.listImportedGames()
            assertEquals(1, listed.size)
            assertEquals("custom_neon_breakout", listed[0].id)
            assertNotNull(mgr.resolveAssetFile(ok.record.id, "index.html"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `import wrapped zip unwraps top folder and supports inplace upgrade`() {
        val root = createTempRoot()
        try {
            val mgr = GamePackageManager(root)
            val zipV1 = buildZip(
                mapOf(
                    "flappy_pkg/manifest.json" to """{"id":"flappy_sky","title":"飞扬小鸟","version":"1.0.0","iconEmoji":"🐦"}""",
                    "flappy_pkg/index.html" to "<!DOCTYPE html><html><body>v1</body></html>",
                    "flappy_pkg/js/app.js" to "console.log('v1');"
                )
            )
            val res1 = mgr.importFromStream(ByteArrayInputStream(zipV1), "flappy.zip")
            assertTrue(res1 is GameImportResult.Success)
            val ok1 = res1 as GameImportResult.Success
            assertFalse(ok1.isUpdate)
            assertEquals("custom_flappy_sky", ok1.record.id)
            assertNotNull(mgr.resolveAssetFile(ok1.record.id, "js/app.js"))

            // Upgrade same id to v2.0.0
            val zipV2 = buildZip(
                mapOf(
                    "manifest.json" to """{"id":"flappy_sky","title":"飞扬小鸟 Pro","version":"2.0.0","iconEmoji":"🐦"}""",
                    "index.html" to "<!DOCTYPE html><html><body>v2</body></html>"
                )
            )
            val res2 = mgr.importFromStream(ByteArrayInputStream(zipV2), "flappy_v2.gamebox")
            assertTrue(res2 is GameImportResult.Success)
            val ok2 = res2 as GameImportResult.Success
            assertTrue(ok2.isUpdate)
            assertEquals("2.0.0", ok2.record.version)
            assertEquals("飞扬小鸟 Pro", ok2.record.title)
            assertEquals(1, mgr.listImportedGames().size)
            assertTrue(mgr.resolveAssetFile(ok2.record.id, "index.html")!!.readText().contains("v2"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `zip slip traversal is blocked safely`() {
        val root = createTempRoot()
        try {
            val mgr = GamePackageManager(root)
            val maliciousZip = buildZip(
                mapOf(
                    "../../escape.html" to "<html>pwn</html>",
                    "index.html" to "<html>ok</html>"
                )
            )
            val res = mgr.importFromStream(ByteArrayInputStream(maliciousZip), "bad.zip")
            assertTrue(res is GameImportResult.Failure)
            assertTrue(mgr.listImportedGames().isEmpty())
            assertFalse(File(root.parentFile, "escape.html").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `asset resolver blocks directory traversal and delete cleans files`() {
        val root = createTempRoot()
        try {
            val mgr = GamePackageManager(root)
            val html = "<!DOCTYPE html><html><title>简单测试</title><body>hi</body></html>"
            val res = mgr.importFromStream(ByteArrayInputStream(html.toByteArray()), "simple.html")
            val ok = res as GameImportResult.Success
            assertNull(mgr.resolveAssetFile(ok.record.id, "../.gamebox_meta.json"))
            assertNull(mgr.resolveAssetFile(ok.record.id, "../../etc/passwd"))
            assertNotNull(mgr.resolveAssetFile(ok.record.id, "index.html"))

            assertTrue(mgr.deleteGame(ok.record.id))
            assertTrue(mgr.listImportedGames().isEmpty())
            assertNull(mgr.getRecord(ok.record.id))
        } finally {
            root.deleteRecursively()
        }
    }

    private fun buildBinaryZip(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((path, content) in entries) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    @Test
    fun `import native kotlin dex gbplugin validates magic header and supports inplace upgrade`() {
        val root = createTempRoot()
        try {
            val mgr = GamePackageManager(root)
            val validDexHeader = byteArrayOf(0x64, 0x65, 0x78, 0x0A, 0x30, 0x33, 0x39, 0x00, 0x01, 0x02)
            val pluginJsonV1 = """
                {
                  "id": "space_shooter_native",
                  "title": "星际战机",
                  "version": "1.0.0",
                  "iconEmoji": "🚀",
                  "entryClass": "com.gamebox.plugin.spaceshooter.SpaceShooterPlugin",
                  "dexFile": "classes.dex",
                  "minApiVersion": 1
                }
            """.trimIndent()
            val pkg1 = buildBinaryZip(
                mapOf(
                    "plugin.json" to pluginJsonV1.toByteArray(StandardCharsets.UTF_8),
                    "classes.dex" to validDexHeader
                )
            )

            val res1 = mgr.importFromStream(ByteArrayInputStream(pkg1), "SpaceShooter.gbplugin")
            assertTrue(res1 is GameImportResult.Success)
            val ok1 = res1 as GameImportResult.Success
            assertFalse(ok1.isUpdate)
            assertEquals(GameRuntimeType.NATIVE_DEX, ok1.record.runtimeType)
            assertEquals("com.gamebox.plugin.spaceshooter.SpaceShooterPlugin", ok1.record.entryClass)
            assertEquals("classes.dex", ok1.record.entryFile)

            // Upgrade over previously read-only classes.dex must succeed cleanly
            val pluginJsonV2 = pluginJsonV1.replace("1.0.0", "1.1.0")
            val pkg2 = buildBinaryZip(
                mapOf(
                    "plugin.json" to pluginJsonV2.toByteArray(StandardCharsets.UTF_8),
                    "classes.dex" to validDexHeader
                )
            )
            val res2 = mgr.importFromStream(ByteArrayInputStream(pkg2), "SpaceShooter_v1.1.gbplugin")
            assertTrue(res2 is GameImportResult.Success)
            val ok2 = res2 as GameImportResult.Success
            assertTrue(ok2.isUpdate)
            assertEquals("1.1.0", ok2.record.version)

            assertTrue(mgr.deleteGame(ok2.record.id))
            assertTrue(mgr.listImportedGames().isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `native gbplugin rejects invalid dex magic and unsupported future api version`() {
        val root = createTempRoot()
        try {
            val mgr = GamePackageManager(root)
            val badDexPkg = buildBinaryZip(
                mapOf(
                    "plugin.json" to """{"id":"bad_dex","title":"Bad","entryClass":"com.x.Bad","dexFile":"classes.dex","minApiVersion":1}""".toByteArray(),
                    "classes.dex" to "NOT_A_DEX_FILE".toByteArray()
                )
            )
            assertTrue(mgr.importFromStream(ByteArrayInputStream(badDexPkg), "bad.gbplugin") is GameImportResult.Failure)

            val futureApiPkg = buildBinaryZip(
                mapOf(
                    "plugin.json" to """{"id":"future","title":"Future","entryClass":"com.x.F","dexFile":"classes.dex","minApiVersion":99}""".toByteArray(),
                    "classes.dex" to byteArrayOf(0x64, 0x65, 0x78, 0x0A, 0x30, 0x33, 0x39, 0x00)
                )
            )
            assertTrue(mgr.importFromStream(ByteArrayInputStream(futureApiPkg), "future.gbplugin") is GameImportResult.Failure)
        } finally {
            root.deleteRecursively()
        }
    }
}
