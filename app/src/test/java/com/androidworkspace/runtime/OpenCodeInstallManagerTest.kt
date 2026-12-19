package com.androidworkspace.runtime

import com.androidworkspace.service.EngineType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream

class OpenCodeInstallManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun testEngineTypeFromId() {
        assertEquals(EngineType.AGY, EngineType.fromId(null))
        assertEquals(EngineType.AGY, EngineType.fromId(""))
        assertEquals(EngineType.AGY, EngineType.fromId("agy"))
        assertEquals(EngineType.AGY, EngineType.fromId("unknown"))
        assertEquals(EngineType.OPENCODE, EngineType.fromId("opencode"))
        assertEquals(EngineType.OPENCODE, EngineType.fromId(" OPENCODE "))
        assertEquals(EngineType.CODEX, EngineType.fromId("codex"))
        assertFalse(EngineType.AGY.isExternalCli)
        assertTrue(EngineType.OPENCODE.isExternalCli)
        assertTrue(EngineType.CODEX.isExternalCli)
    }

    @Test
    fun testIsAllowedDownloadUrl_allowsTrustedHttpsHostsOnly() {
        assertTrue(OpenCodeInstallManager.isAllowedDownloadUrl("https://api.github.com/repos/anomalyco/opencode/releases/latest"))
        assertTrue(OpenCodeInstallManager.isAllowedDownloadUrl("https://github.com/anomalyco/opencode/releases/download/v2.5.1/opencode-linux-arm64-musl.tar.gz"))
        assertTrue(OpenCodeInstallManager.isAllowedDownloadUrl("https://objects.githubusercontent.com/github-production-release-asset/123"))
        assertTrue(OpenCodeInstallManager.isAllowedDownloadUrl("https://release-assets.githubusercontent.com/some/path"))

        assertFalse(OpenCodeInstallManager.isAllowedDownloadUrl("http://github.com/anomalyco/opencode"))
        assertFalse(OpenCodeInstallManager.isAllowedDownloadUrl("file:///data/local/tmp/opencode.tar.gz"))
        assertFalse(OpenCodeInstallManager.isAllowedDownloadUrl("https://evil.com/opencode.tar.gz"))
        assertFalse(OpenCodeInstallManager.isAllowedDownloadUrl("https://github.com.evil.com/opencode.tar.gz"))
        assertFalse(OpenCodeInstallManager.isAllowedDownloadUrl("https://evilgithubusercontent.com/opencode.tar.gz"))
        assertFalse(OpenCodeInstallManager.isAllowedDownloadUrl("https://githubusercontent.com/opencode.tar.gz"))
        assertFalse(OpenCodeInstallManager.isAllowedDownloadUrl("https://user:pass@github.com/opencode.tar.gz"))
        assertFalse(OpenCodeInstallManager.isAllowedDownloadUrl("https://github.com:8443/opencode.tar.gz"))
        assertFalse(OpenCodeInstallManager.isAllowedDownloadUrl(""))
        assertFalse(OpenCodeInstallManager.isAllowedDownloadUrl("not a url"))
    }

    @Test
    fun testParseSha256FromChecksums() {
        val hash = "BEFA94DD732DBB13CFC10C01BB5C84CBA25885EE82B4FA8EDF656D6958FF96D7"
        val gnuText = """
            # checksums
            0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef  opencode-linux-x64.tar.gz
            $hash *./opencode-linux-arm64-musl.tar.gz
        """.trimIndent()
        assertEquals(
            hash.lowercase(),
            OpenCodeInstallManager.parseSha256FromChecksums(gnuText, "opencode-linux-arm64-musl.tar.gz")
        )

        val bsdText = "SHA256 (opencode-linux-arm64-musl.tar.gz) = ${hash.lowercase()}"
        assertEquals(
            hash.lowercase(),
            OpenCodeInstallManager.parseSha256FromChecksums(bsdText, "opencode-linux-arm64-musl.tar.gz")
        )

        assertNull(OpenCodeInstallManager.parseSha256FromChecksums(gnuText, "missing-asset.tar.gz"))
        assertNull(OpenCodeInstallManager.parseSha256FromChecksums("not-a-hex-hash  opencode-linux-arm64-musl.tar.gz", "opencode-linux-arm64-musl.tar.gz"))
        assertNull(OpenCodeInstallManager.parseSha256FromChecksums("", "opencode-linux-arm64-musl.tar.gz"))
    }

    @Test
    fun testValidateElfBinary_aarch64AndInvalidCases() {
        val validElf = tempFolder.newFile("opencode_aarch64")
        validElf.writeBytes(
            byteArrayOf(
                0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte(),
                0x02, 0x01, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
                0x02, 0x00,
                0xB7.toByte(), 0x00
            )
        )
        assertTrue(OpenCodeInstallManager.validateElfBinary(validElf))

        val x86Elf = tempFolder.newFile("opencode_x86")
        x86Elf.writeBytes(
            byteArrayOf(
                0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte(),
                0x02, 0x01, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
                0x02, 0x00,
                0x3E.toByte(), 0x00
            )
        )
        assertFalse(OpenCodeInstallManager.validateElfBinary(x86Elf))

        val textFile = tempFolder.newFile("not_elf")
        textFile.writeText("#!/bin/sh\necho hi\n")
        assertFalse(OpenCodeInstallManager.validateElfBinary(textFile))

        val missing = File(tempFolder.root, "missing")
        assertFalse(OpenCodeInstallManager.validateElfBinary(missing))
    }

    @Test
    fun testExtractBinaryFromTarGz_ustarPrefixAndSecurityChecks() {
        val payload = ByteArray(1024) { 0x5A }
        // Put valid AArch64 ELF header at start of payload
        byteArrayOf(
            0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte(),
            0x02, 0x01, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x02, 0x00, 0xB7.toByte(), 0x00
        ).copyInto(payload, 0)

        val archive = tempFolder.newFile("opencode-linux-arm64-musl.tar.gz")
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { gzos ->
            // Entry 1: malicious traversal entry (must be skipped cleanly)
            val badPayload = ByteArray(600) { 0x11 }
            gzos.write(createUstarHeader(name = "../../evil.sh", prefix = "", size = badPayload.size, typeFlag = '0'))
            gzos.write(badPayload)
            gzos.write(ByteArray(512 - (badPayload.size % 512)))

            // Entry 2: symlink named opencode (must be ignored)
            gzos.write(createUstarHeader(name = "opencode", prefix = "bin", size = 0, typeFlag = '2'))

            // Entry 3: real regular file using ustar prefix
            gzos.write(createUstarHeader(name = "opencode", prefix = "opencode-linux-arm64-musl/bin", size = payload.size, typeFlag = '0'))
            gzos.write(payload)
            val pad = if (payload.size % 512 != 0) 512 - (payload.size % 512) else 0
            if (pad > 0) gzos.write(ByteArray(pad))

            gzos.write(ByteArray(1024))
        }
        archive.writeBytes(baos.toByteArray())

        val outDir = tempFolder.newFolder("alpine_bin")
        val dest = File(outDir, "opencode")
        assertTrue(OpenCodeInstallManager.extractBinaryFromTarGz(archive, dest))
        assertTrue(dest.exists())
        assertEquals(payload.size.toLong(), dest.length())
        assertTrue(OpenCodeInstallManager.validateElfBinary(dest))

        // Tar-Slip destination check
        val escapedDest = File(outDir, "../escaped/opencode")
        assertFalse(OpenCodeInstallManager.extractBinaryFromTarGz(archive, escapedDest))
    }

    @Test
    fun testExtractBinaryFromTarGz_truncatedEntryReturnsFalse() {
        val archive = tempFolder.newFile("truncated.tar.gz")
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { gzos ->
            gzos.write(createUstarHeader(name = "opencode", prefix = "", size = 4096, typeFlag = '0'))
            gzos.write(ByteArray(512)) // truncated before 4096 bytes
        }
        archive.writeBytes(baos.toByteArray())

        val outDir = tempFolder.newFolder("trunc_bin")
        val dest = File(outDir, "opencode")
        assertFalse(OpenCodeInstallManager.extractBinaryFromTarGz(archive, dest))
        assertFalse(dest.exists())
    }

    @Test
    fun testExtractBinaryFromTarGz_malformedNonBlankOctalSizeReturnsFalse() {
        val archive = tempFolder.newFile("bad_octal.tar.gz")
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { gzos ->
            val header = createUstarHeader(name = "opencode", prefix = "", size = 0, typeFlag = '0')
            "notoctal    ".toByteArray(Charsets.US_ASCII).copyInto(header, 124)
            gzos.write(header)
            gzos.write(ByteArray(1024))
        }
        archive.writeBytes(baos.toByteArray())

        val outDir = tempFolder.newFolder("bad_octal_bin")
        val dest = File(outDir, "opencode")
        assertFalse(OpenCodeInstallManager.extractBinaryFromTarGz(archive, dest))
        assertFalse(dest.exists())
    }

    @Test
    fun testExtractBinaryFromTarGz_nullTypeFlagExtractsAndUnsafePathsRejected() {
        val payload = ByteArray(1024) { 0x5A }
        byteArrayOf(
            0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte(),
            0x02, 0x01, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x02, 0x00, 0xB7.toByte(), 0x00
        ).copyInto(payload, 0)

        // Archive with unsafe leading '/' and '\' entries only -> must return false
        val unsafeArchive = tempFolder.newFile("unsafe_paths.tar.gz")
        ByteArrayOutputStream().use { baos ->
            GZIPOutputStream(baos).use { gzos ->
                gzos.write(createUstarHeader(name = "/usr/local/bin/opencode", prefix = "", size = payload.size, typeFlag = '\u0000'))
                gzos.write(payload)
                gzos.write(createUstarHeader(name = "bin\\opencode", prefix = "", size = payload.size, typeFlag = '0'))
                gzos.write(payload)
                gzos.write(ByteArray(1024))
            }
            unsafeArchive.writeBytes(baos.toByteArray())
        }
        val unsafeOutDir = tempFolder.newFolder("unsafe_bin")
        val unsafeDest = File(unsafeOutDir, "opencode")
        assertFalse(OpenCodeInstallManager.extractBinaryFromTarGz(unsafeArchive, unsafeDest))
        assertFalse(unsafeDest.exists())

        // Archive with unsafe entries followed by a valid entry with typeFlag = '\u0000' -> extracts valid entry
        val validNullFlagArchive = tempFolder.newFile("null_typeflag.tar.gz")
        ByteArrayOutputStream().use { baos ->
            GZIPOutputStream(baos).use { gzos ->
                gzos.write(createUstarHeader(name = "/opencode", prefix = "", size = payload.size, typeFlag = '0'))
                gzos.write(payload)
                gzos.write(createUstarHeader(name = "dir\\opencode", prefix = "", size = payload.size, typeFlag = '0'))
                gzos.write(payload)
                gzos.write(createUstarHeader(name = "opencode", prefix = "bin", size = payload.size, typeFlag = '\u0000'))
                gzos.write(payload)
                gzos.write(ByteArray(1024))
            }
            validNullFlagArchive.writeBytes(baos.toByteArray())
        }
        val validOutDir = tempFolder.newFolder("null_flag_bin")
        val validDest = File(validOutDir, "opencode")
        assertTrue(OpenCodeInstallManager.extractBinaryFromTarGz(validNullFlagArchive, validDest))
        assertTrue(validDest.exists())
        assertEquals(payload.size.toLong(), validDest.length())
        assertTrue(OpenCodeInstallManager.validateElfBinary(validDest))
    }

    private fun createUstarHeader(name: String, prefix: String, size: Int, typeFlag: Char): ByteArray {
        val header = ByteArray(512)
        name.toByteArray(Charsets.US_ASCII).copyInto(header, 0)
        String.format("%011o ", size).toByteArray(Charsets.US_ASCII).copyInto(header, 124)
        header[156] = typeFlag.code.toByte()
        if (prefix.isNotEmpty()) {
            prefix.toByteArray(Charsets.US_ASCII).copyInto(header, 345)
        }
        return header
    }
}
