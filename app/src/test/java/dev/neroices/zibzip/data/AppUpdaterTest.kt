package dev.neroices.zibzip.data

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.net.InetSocketAddress

class AppUpdaterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `parsePublishedAt reads ISO timestamps and ignores junk`() {
        assertEquals(1_797_028_009_000L, parsePublishedAt("2026-12-11T22:26:49Z"))
        assertEquals(0L, parsePublishedAt(""))
        assertEquals(0L, parsePublishedAt("not a date"))
    }

    @Test
    fun `SemVer orders alpha, beta, stable, and 4-part versions numerically`() {
        val alpha = SemVer.parse("v0.2.0-alpha")!!
        val alphaDev = SemVer.parse("0.2.0-alpha+121")!!
        val alpha1 = SemVer.parse("v0.2.0-alpha.1")!!
        val alpha2 = SemVer.parse("0.2.0-alpha.2")!!
        val alpha10 = SemVer.parse("0.2.0-alpha.10")!!
        val beta1 = SemVer.parse("v0.2.0-beta.1")!!
        val stable = SemVer.parse("v1.0.0")!!
        val postStable = SemVer.parse("v1.0.0.120")!!

        assertEquals(0, alpha.compareTo(alphaDev))
        assertTrue(alphaDev < alpha1)
        assertTrue(alpha1 < alpha2)
        assertTrue(alpha2 < alpha10)
        assertTrue(alpha10 < beta1)
        assertTrue(beta1 < stable)
        assertTrue(stable < postStable)
    }

    @Test
    fun `selectBestApkAsset prioritizes device ABIs then universal`() {
        val assets = listOf(
            GitHubAssetDto("SHA256SUMS.txt", "https://example.com/sums.txt", 128),
            GitHubAssetDto("app-armeabi-v7a-release.apk", "https://example.com/v7.apk", 100),
            GitHubAssetDto("app-universal-release.apk", "https://example.com/univ.apk", 200),
            GitHubAssetDto("app-arm64-v8a-release.apk", "https://example.com/v8.apk", 150),
        )

        assertEquals(
            "app-arm64-v8a-release.apk",
            selectBestApkAsset(assets, listOf("arm64-v8a", "armeabi-v7a"))?.name,
        )
        assertEquals(
            "app-universal-release.apk",
            selectBestApkAsset(assets, listOf("riscv64"))?.name,
        )

        val splitOnly = listOf(
            GitHubAssetDto("app-arm64-v8a-release.apk", "https://example.com/v8.apk", 150),
        )
        assertNull(selectBestApkAsset(splitOnly, listOf("x86_64")))
        assertNull(
            selectLatestUpdate(
                releases = listOf(GitHubReleaseDto(tagName = "v0.3.0", assets = splitOnly)),
                currentVersion = "0.2.0",
                supportedAbis = listOf("x86_64"),
            ),
        )
    }

    @Test
    fun `selectLatestUpdate skips drafts and picks highest newer release`() {
        val releases = listOf(
            GitHubReleaseDto(
                tagName = "v0.2.0-alpha.99",
                draft = true,
                assets = listOf(GitHubAssetDto("app-arm64-v8a-release.apk", "https://example.com/draft.apk")),
            ),
            GitHubReleaseDto(
                tagName = "v0.2.0-alpha.50",
                assets = listOf(
                    GitHubAssetDto("app-arm64-v8a-release.apk", "https://example.com/alpha50.apk", 4096),
                    GitHubAssetDto("SHA256SUMS.txt", "https://example.com/SHA256SUMS.txt", 128),
                ),
            ),
            GitHubReleaseDto(
                tagName = "v0.1.9",
                assets = listOf(GitHubAssetDto("app-universal-release.apk", "https://example.com/019.apk", 2048)),
            ),
        )

        val picked = selectLatestUpdate(
            releases = releases,
            currentVersion = "0.2.0-alpha.10",
            supportedAbis = listOf("arm64-v8a"),
        )
        assertEquals("0.2.0-alpha.50", picked?.versionName)
        assertEquals("app-arm64-v8a-release.apk", picked?.apkName)
        assertEquals("https://example.com/SHA256SUMS.txt", picked?.checksumUrl)

        val withoutChecksums = selectLatestUpdate(
            releases = listOf(
                GitHubReleaseDto(
                    tagName = "v0.2.0-alpha.50",
                    assets = listOf(GitHubAssetDto("app-arm64-v8a-release.apk", "https://example.com/alpha50.apk", 4096)),
                ),
            ),
            currentVersion = "0.2.0-alpha.10",
            supportedAbis = listOf("arm64-v8a"),
        )
        assertEquals("", withoutChecksums?.checksumUrl)

        assertNull(
            selectLatestUpdate(
                releases = releases,
                currentVersion = "0.2.0-alpha.50",
                supportedAbis = listOf("arm64-v8a"),
            ),
        )
    }

    @Test
    fun `selectLatestUpdate ignores pre-releases for a stable install`() {
        val releases = listOf(
            GitHubReleaseDto(
                tagName = "v0.3.0-alpha.1",
                assets = listOf(GitHubAssetDto("app-universal-release.apk", "https://example.com/next.apk", 2048)),
            ),
            GitHubReleaseDto(
                tagName = "v0.2.0",
                assets = listOf(GitHubAssetDto("app-universal-release.apk", "https://example.com/stable.apk", 2048)),
            ),
        )

        assertNull(
            selectLatestUpdate(
                releases = releases,
                currentVersion = "0.2.0",
                supportedAbis = listOf("arm64-v8a"),
            ),
        )
    }

    @Test
    fun `parseSha256ForFile matches exact file entries and ignores malformed lines`() {
        val hash = "217a083e4380bc0dfb5e89b1fdf6165174f053bbbafdbe3ba83d8682e03d2e7b"
        val sums = """
            short  app-universal-release.apk
            ${"0".repeat(64)}  other.apk
            ${hash.uppercase()} *app-universal-release.apk
        """.trimIndent()

        assertEquals(hash, parseSha256ForFile(sums, "app-universal-release.apk"))
        assertNull(parseSha256ForFile(sums, "missing.apk"))
        assertNull(parseSha256ForFile("not-a-hash  app-universal-release.apk", "app-universal-release.apk"))
    }

    @Test
    fun `downloadToFile writes complete payload and rejects truncated or error responses`() {
        val payload = "PK\u0003\u0004valid-apk-payload".toByteArray()
        val payloadSha256 = "217a083e4380bc0dfb5e89b1fdf6165174f053bbbafdbe3ba83d8682e03d2e7b"
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/ok.apk") { exchange ->
            exchange.sendResponseHeaders(200, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }
        server.createContext("/truncated.apk") { exchange ->
            exchange.sendResponseHeaders(200, 1024L)
            exchange.responseBody.use { it.write(byteArrayOf(1, 2, 3, 4)) }
        }
        server.createContext("/missing.apk") { exchange ->
            exchange.sendResponseHeaders(404, -1L)
            exchange.close()
        }
        server.start()
        try {
            val port = server.address.port
            val dir = tempFolder.newFolder("updates")

            val okFile = runBlocking {
                downloadToFile(
                    downloadUrl = "http://127.0.0.1:$port/ok.apk",
                    fileName = "ok.apk",
                    fallbackTotalBytes = 0L,
                    dir = dir,
                    userAgent = "zibzip-test",
                    expectedSha256 = payloadSha256,
                    onProgress = { _, _ -> },
                )
            }
            assertArrayEquals(payload, okFile.readBytes())
            assertFalse(dir.resolve("ok.apk.part").exists())

            assertThrows(IOException::class.java) {
                runBlocking {
                    downloadToFile(
                        downloadUrl = "http://127.0.0.1:$port/truncated.apk",
                        fileName = "truncated.apk",
                        fallbackTotalBytes = 1024L,
                        dir = dir,
                        userAgent = "zibzip-test",
                        expectedSha256 = payloadSha256,
                        onProgress = { _, _ -> },
                    )
                }
            }
            assertFalse(dir.resolve("truncated.apk").exists())
            assertFalse(dir.resolve("truncated.apk.part").exists())

            assertThrows(IOException::class.java) {
                runBlocking {
                    downloadToFile(
                        downloadUrl = "http://127.0.0.1:$port/missing.apk",
                        fileName = "missing.apk",
                        fallbackTotalBytes = 0L,
                        dir = dir,
                        userAgent = "zibzip-test",
                        expectedSha256 = payloadSha256,
                        onProgress = { _, _ -> },
                    )
                }
            }
            assertFalse(dir.resolve("missing.apk").exists())
            assertFalse(dir.resolve("missing.apk.part").exists())

            assertThrows(IOException::class.java) {
                runBlocking {
                    downloadToFile(
                        downloadUrl = "http://127.0.0.1:$port/ok.apk",
                        fileName = "wrong-hash.apk",
                        fallbackTotalBytes = 0L,
                        dir = dir,
                        userAgent = "zibzip-test",
                        expectedSha256 = "0".repeat(64),
                        onProgress = { _, _ -> },
                    )
                }
            }
            assertFalse(dir.resolve("wrong-hash.apk").exists())
            assertFalse(dir.resolve("wrong-hash.apk.part").exists())
        } finally {
            server.stop(0)
        }
    }
}
