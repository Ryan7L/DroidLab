package per.goweii.wanandroid.core.util.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import per.goweii.wanandroid.core.network.NetworkConfig
import java.io.File

class FileUtilsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `deleteContents preserves root directory and skips managed subdirectories`() {
        val root = tempFolder.newFolder("cache_root")
        val managedDir = File(root, CacheUtils.IMAGE_CACHE_DIR).apply { mkdirs() }
        val managedFile = File(managedDir, "journal").apply { writeText("ok") }
        val strayDir = File(root, "stray_sdk").apply { mkdirs() }
        val strayNested = File(strayDir, "temp.dat").apply { writeText("12345") }
        val strayFile = File(root, "legacy.apk").apply { writeText("apk") }

        val result = FileUtils.deleteContents(root, exceptNames = CacheUtils.MANAGED_CACHE_DIRS)

        assertTrue(result)
        assertTrue(root.isDirectory)
        assertTrue(managedDir.isDirectory)
        assertTrue(managedFile.isFile)
        assertFalse(strayDir.exists())
        assertFalse(strayNested.exists())
        assertFalse(strayFile.exists())
    }

    @Test
    fun `pruneDirectory removes expired files future timestamps and stale part files while keeping active part`() {
        val dir = tempFolder.newFolder("shared_images")
        val now = 1_700_000_000_000L
        val maxAgeMs = CacheUtils.SHARED_IMAGES_MAX_AGE_MS

        val expired = File(dir, "expired.jpg").apply {
            writeBytes(ByteArray(128))
            setLastModified(now - maxAgeMs - 1_000L)
        }
        val futureClockSkew = File(dir, "future.jpg").apply {
            writeBytes(ByteArray(128))
            setLastModified(now + 60_000L)
        }
        val stalePart = File(dir, "broken.jpg.part").apply {
            writeBytes(ByteArray(64))
            setLastModified(now - 20L * 60L * 1000L)
        }
        val activePart = File(dir, "downloading.jpg.part").apply {
            writeBytes(ByteArray(64))
            setLastModified(now - 1_000L)
        }
        val fresh = File(dir, "fresh.jpg").apply {
            writeBytes(ByteArray(128))
            setLastModified(now - 60_000L)
        }

        FileUtils.pruneDirectory(
            dir = dir,
            maxAgeMs = maxAgeMs,
            maxBytes = CacheUtils.SHARED_IMAGES_MAX_BYTES,
            nowMs = now,
        )

        assertFalse(expired.exists())
        assertFalse(futureClockSkew.exists())
        assertFalse(stalePart.exists())
        assertTrue(activePart.exists())
        assertTrue(fresh.exists())
    }

    @Test
    fun `pruneDirectory evicts oldest files first when exceeding maxBytes`() {
        val dir = tempFolder.newFolder("lru_cache")
        val now = 1_700_000_000_000L

        val oldest = File(dir, "oldest.jpg").apply {
            writeBytes(ByteArray(100))
            setLastModified(now - 30_000L)
        }
        val middle = File(dir, "middle.jpg").apply {
            writeBytes(ByteArray(100))
            setLastModified(now - 20_000L)
        }
        val newest = File(dir, "newest.jpg").apply {
            writeBytes(ByteArray(100))
            setLastModified(now - 10_000L)
        }

        FileUtils.pruneDirectory(
            dir = dir,
            maxAgeMs = 60L * 60L * 1000L,
            maxBytes = 200L,
            nowMs = now,
        )

        assertFalse(oldest.exists())
        assertTrue(middle.exists())
        assertTrue(newest.exists())
        assertEquals(200L, FileUtils.getSize(dir))
    }

    @Test
    fun `pruneDirectory preserves protected newly written file even when larger than maxBytes`() {
        val dir = tempFolder.newFolder("shared_images_large")
        val now = 1_700_000_000_000L

        val oldFile = File(dir, "old.jpg").apply {
            writeBytes(ByteArray(120))
            setLastModified(now - 20_000L)
        }
        val justDownloaded = File(dir, "large_new.jpg").apply {
            writeBytes(ByteArray(300))
            setLastModified(now + 5_000L)
        }

        FileUtils.pruneDirectory(
            dir = dir,
            maxAgeMs = CacheUtils.SHARED_IMAGES_MAX_AGE_MS,
            maxBytes = 200L,
            nowMs = now,
            protectedFileNames = setOf(justDownloaded.name),
        )

        assertFalse(oldFile.exists())
        assertTrue(justDownloaded.exists())
        assertEquals(40L * 1024L * 1024L, CacheUtils.SHARED_IMAGES_MAX_BYTES)
    }

    @Test
    fun `default HTTP cache max size is 20MB and managed dirs include core caches`() {
        val config = NetworkConfig.Builder().build()
        assertEquals(20L * 1024L * 1024L, config.cacheMaxSize)
        assertTrue(CacheUtils.IMAGE_CACHE_DIR in CacheUtils.MANAGED_CACHE_DIRS)
        assertTrue(CacheUtils.HTTP_CACHE_DIR in CacheUtils.MANAGED_CACHE_DIRS)
        assertTrue(CacheUtils.READER_CACHE_DIR in CacheUtils.MANAGED_CACHE_DIRS)
        assertTrue(CacheUtils.SHARED_IMAGES_DIR in CacheUtils.MANAGED_CACHE_DIRS)
        assertTrue(CacheUtils.APK_CACHE_DIR in CacheUtils.MANAGED_CACHE_DIRS)
    }
}
