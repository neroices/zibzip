package dev.neroices.zibzip.data

import dev.neroices.zibzip.domain.ProgressListener
import dev.neroices.zibzip.domain.ZibZipException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileOperationsTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val ops = FileOperations()

    @Test
    fun copy_addsSuffixOnNameClash_andKeepsOriginals() {
        runBlocking {
            val src = tmp.newFile("a.txt").apply { writeText("x") }
            val dir = tmp.newFolder("d")
            File(dir, "a.txt").writeText("existing")

            val copies = ops.copy(listOf(src), dir)

            assertEquals("a (1).txt", copies.single().name)
            assertEquals("existing", File(dir, "a.txt").readText())
            assertEquals("x", File(dir, "a (1).txt").readText())
            assertTrue(src.exists())
        }
    }

    @Test
    fun copy_allocatesDistinctNamesForIdenticalNamesInSameBatch() {
        runBlocking {
            val dir1 = tmp.newFolder("dir1")
            val dir2 = tmp.newFolder("dir2")
            val f1 = File(dir1, "item.txt").apply { writeText("one") }
            val f2 = File(dir2, "item.txt").apply { writeText("two") }
            val dest = tmp.newFolder("dest_batch")

            val copies = ops.copy(listOf(f1, f2), dest)

            assertEquals(2, copies.size)
            assertEquals("item.txt", copies[0].name)
            assertEquals("item (1).txt", copies[1].name)
            assertTrue(File(dest, "item.txt").exists())
            assertTrue(File(dest, "item (1).txt").exists())
        }
    }

    @Test
    fun copy_folderRecursively() {
        runBlocking {
            val src = tmp.newFolder("tree")
            File(src, "n/m").mkdirs()
            File(src, "n/m/f.txt").writeText("deep")
            val dest = tmp.newFolder("dest")

            ops.copy(listOf(src), dest)

            assertEquals("deep", File(dest, "tree/n/m/f.txt").readText())
        }
    }

    @Test
    fun copy_cancellationRemovesPartialDestination() {
        runBlocking {
            val src = tmp.newFile("large.bin").apply { writeBytes(ByteArray(32 * 1024 * 1024)) }
            val dest = tmp.newFolder("dest")
            val token = NativeArchiveBridge.nativeCreateCancelToken()
            try {
                val failure = runCatching {
                    withContext(CancelTokenContext(token)) {
                        ops.copy(listOf(src), dest, ProgressListener { done, _, _ ->
                            if (done > 0) NativeArchiveBridge.nativeCancelOperation(token)
                        })
                    }
                }.exceptionOrNull()

                assertTrue(failure is CancellationException)
                assertTrue(dest.listFiles().isNullOrEmpty())
            } finally {
                NativeArchiveBridge.nativeFreeCancelToken(token)
            }
        }
    }

    @Test
    fun copy_folderIntoItself_isRejected() {
        runBlocking {
            val src = tmp.newFolder("self")
            val inner = File(src, "inner").also { it.mkdirs() }
            try {
                ops.copy(listOf(src), inner)
                fail("expected Unsupported")
            } catch (e: ZibZipException.Unsupported) {
            }
        }
    }

    @Test
    fun move_renamesAndHandlesClash() {
        runBlocking {
            val src = tmp.newFile("m.txt").apply { writeText("moved") }
            val dest = tmp.newFolder("to")
            File(dest, "m.txt").writeText("blocker")

            assertEquals(1, ops.move(listOf(src), dest))

            assertFalse(src.exists())
            assertEquals("moved", File(dest, "m (1).txt").readText())
            assertEquals("blocker", File(dest, "m.txt").readText())
        }
    }

    @Test
    fun delete_removesTrees() {
        runBlocking {
            val dir = tmp.newFolder("gone")
            File(dir, "a/b").mkdirs()
            File(dir, "a/b/c.txt").writeText("c")

            ops.delete(listOf(dir))

            assertFalse(dir.exists())
        }
    }

    @Test
    fun rename_validatesNames() {
        runBlocking {
            val f = tmp.newFile("old.txt")
            tmp.newFile("taken.txt")
            for (bad in listOf("", "  ", "a/b", "..", ".")) {
                try {
                    ops.rename(f, bad)
                    fail("expected InvalidName for '$bad'")
                } catch (e: ZibZipException.InvalidName) {
                }
            }
            try {
                ops.rename(f, "taken.txt")
                fail("expected AlreadyExists")
            } catch (e: ZibZipException.AlreadyExists) {
            }
            assertEquals("new.txt", ops.rename(f, "new.txt").name)
        }
    }

    @Test
    fun rename_rejectsCaseOnlyClashOnCaseSensitiveStorage() {
        runBlocking {
            val lower = tmp.newFile("report.txt").apply { writeText("lower") }
            val upper = tmp.newFile("Report.txt").apply { writeText("upper") }
            try {
                ops.rename(lower, "Report.txt")
                fail("expected AlreadyExists")
            } catch (e: ZibZipException.AlreadyExists) {
            }
            assertEquals("upper", upper.readText())
            assertEquals("lower", lower.readText())
        }
    }

    @Test
    fun createFile_restrictedMapsFailedCreateToIo() = runBlocking {
        val parent = File("/storage/emulated/0/Android/data/com.example/files")
        val ops = FileOperations(FakeBridge())

        val failure = runCatching { ops.createFile(parent, "new.txt") }.exceptionOrNull()

        assertTrue(failure is ZibZipException.Io)
    }

    @Test
    fun rename_restrictedAllowsCaseOnlyRenameOfSameFile() = runBlocking {
        val source = File("/storage/emulated/0/Android/data/com.example/files/Photo.jpg")
        val targetPath = "/storage/emulated/0/Android/data/com.example/files/photo.jpg"
        val bridge = FakeBridge().apply {
            existing += targetPath
            sameFile = true
        }
        val ops = FileOperations(bridge)

        val renamed = ops.rename(source, "photo.jpg")

        assertEquals("photo.jpg", renamed.name)
        assertEquals(1, bridge.renameCalls)
    }

    @Test
    fun rename_restrictedRejectsDifferentExistingTarget() = runBlocking {
        val source = File("/storage/emulated/0/Android/data/com.example/files/Photo.jpg")
        val targetPath = "/storage/emulated/0/Android/data/com.example/files/photo.jpg"
        val bridge = FakeBridge().apply {
            existing += targetPath
            sameFile = false
        }
        val ops = FileOperations(bridge)

        val failure = runCatching { ops.rename(source, "photo.jpg") }.exceptionOrNull()

        assertTrue(failure is ZibZipException.AlreadyExists)
        assertEquals(0, bridge.renameCalls)
    }

    @Test
    fun createFolder_rejectsDuplicates() {
        runBlocking {
            ops.createFolder(tmp.root, "docs")
            try {
                ops.createFolder(tmp.root, "docs")
                fail("expected AlreadyExists")
            } catch (e: ZibZipException.AlreadyExists) {
            }
        }
    }

    @Test
    fun folderStats_countsRecursively() {
        runBlocking {
            val dir = tmp.newFolder("stats")
            File(dir, "x").mkdirs()
            File(dir, "a.bin").writeBytes(ByteArray(10))
            File(dir, "x/b.bin").writeBytes(ByteArray(20))
            val s = ops.folderStats(dir)
            assertEquals(30L, s.bytes)
            assertEquals(2, s.files)
            assertEquals(1, s.folders)
        }
    }

    @Test
    fun sha256_computesCorrectChecksum() = runBlocking {
        val file = tmp.newFile("sample.txt").apply { writeText("hello world\n") }
        val expected = "a948904f2f0f479b8f8197694b30184b0d2ed1c1cd2a1ec0fb85d299a192a447"
        val actual = ops.sha256(file)
        assertEquals(expected, actual)
    }

    @Test
    fun sha256_emptyFile() = runBlocking {
        val file = tmp.newFile("empty.txt")
        val expected = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
        val actual = ops.sha256(file)
        assertEquals(expected, actual)
    }

    private class FakeBridge : ShizukuFileAccess {
        val existing = mutableSetOf<String>()
        var sameFile = false
        var renameCalls = 0

        override suspend fun exists(path: String): Boolean = path in existing

        override suspend fun isDirectory(path: String): Boolean = true

        override suspend fun mkdirs(path: String): Boolean = true

        override suspend fun createFile(path: String): Boolean = false

        override suspend fun renameTo(srcPath: String, destPath: String): Boolean {
            renameCalls++
            return true
        }

        override suspend fun deletePaths(paths: List<String>): Int = paths.size

        override suspend fun copyPath(srcPath: String, destPath: String): Boolean = true

        override suspend fun folderStats(path: String): FolderStats = FolderStats(0L, 0, 0)

        override suspend fun sha256(path: String): String = ""

        override suspend fun isSameFile(path1: String, path2: String): Boolean = sameFile
    }
}

