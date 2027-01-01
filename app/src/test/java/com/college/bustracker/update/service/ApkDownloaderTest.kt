package com.college.bustracker.update.service

import android.content.ContextWrapper
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ApkDownloaderTest {

    private lateinit var tempCacheDir: File
    private lateinit var fakeContext: ContextWrapper

    @Before
    fun setUp() {
        tempCacheDir = Files.createTempDirectory("apk_downloader_test").toFile()
        fakeContext = object : ContextWrapper(null) {
            override fun getCacheDir(): File = tempCacheDir
        }
    }

    @After
    fun tearDown() {
        tempCacheDir.deleteRecursively()
    }

    @Test
    fun `cleanupStaleApks deletes stale apk and download files while keeping keepFileName`() {
        val updatesDir = File(tempCacheDir, "updates").apply { mkdirs() }
        val keepFile = File(updatesDir, "FleetX_v1.0.59.apk").apply { writeText("current") }
        val staleApk = File(updatesDir, "FleetX_v1.0.58.apk").apply { writeText("old-apk") }
        val staleDownload = File(updatesDir, "FleetX_v1.0.57.apk.download").apply { writeText("partial") }
        val keepDownload = File(updatesDir, "FleetX_v1.0.59.apk.download").apply { writeText("stale-partial") }
        val siblingCacheFile = File(tempCacheDir, "other_cache_file.txt").apply { writeText("keep-me") }

        ApkDownloader.cleanupStaleApks(fakeContext, keepFileName = keepFile.name)

        assertTrue("keepFileName should be preserved", keepFile.exists())
        assertFalse("Stale .apk should be deleted", staleApk.exists())
        assertFalse("Stale .download should be deleted", staleDownload.exists())
        assertFalse("Partial .download matching prefix should still be deleted", keepDownload.exists())
        assertTrue("Files outside cacheDir/updates must not be touched", siblingCacheFile.exists())
    }

    @Test
    fun `cleanupStaleApks deletes all files when keepFileName is null`() {
        val updatesDir = File(tempCacheDir, "updates").apply { mkdirs() }
        val apk1 = File(updatesDir, "FleetX_v1.0.58.apk").apply { writeText("a") }
        val dl1 = File(updatesDir, "FleetX_v1.0.59.apk.download").apply { writeText("b") }

        ApkDownloader.cleanupStaleApks(fakeContext, keepFileName = null)

        assertFalse(apk1.exists())
        assertFalse(dl1.exists())
    }

    @Test
    fun `cleanupStaleApks is safe no-op when updates directory does not exist`() {
        ApkDownloader.cleanupStaleApks(fakeContext, keepFileName = "FleetX_v1.0.59.apk")
        assertFalse(File(tempCacheDir, "updates").exists())
    }
}
