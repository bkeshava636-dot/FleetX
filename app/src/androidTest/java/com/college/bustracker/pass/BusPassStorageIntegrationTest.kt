package com.college.bustracker.pass

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.college.bustracker.pass.storage.BusPassStorage
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class BusPassStorageIntegrationTest {

    @Test
    fun savesAndLoadsWebpBusPassCleanly() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val tempDir = File(context.cacheDir, "test_bus_pass_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val storage = BusPassStorage(tempDir)
            val front = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
            val back = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)

            val saveResult = storage.saveBusPass(front, back)
            assertTrue(saveResult.isSuccess)

            val loaded = storage.loadBusPass()
            assertNotNull(loaded)
            assertTrue(loaded!!.frontImagePath.endsWith(".webp"))
            assertTrue(loaded.backImagePath.endsWith(".webp"))
            assertNotNull(storage.loadBitmap(loaded.frontImagePath))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
