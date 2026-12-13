package tech.rimolde.partydrop.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseCheckTest {
    private val release = Release(
        "v1.1.0",
        listOf(
            Release.Asset("partydrop-1.1.0-arm64-v8a.apk", "https://x/arm", "sha256:00"),
            Release.Asset("partydrop-1.1.0-x86_64.apk", "https://x/x86", "sha256:00"),
        ),
    )

    @Test fun copypartyDownloadWhenMissingOrDifferent() {
        val r = Release("v1.20.0", emptyList())
        assertTrue(ReleaseCheck.copypartyNeedsDownload(null, false, r))
        assertTrue(ReleaseCheck.copypartyNeedsDownload("v1.19.0", true, r))
        assertFalse(ReleaseCheck.copypartyNeedsDownload("v1.20.0", true, r))
    }

    @Test fun newerAppAnnounced() {
        assertEquals("1.1.0", ReleaseCheck.newerApp("1.0.0", release))
        assertEquals("1.1.0", ReleaseCheck.newerApp("1.1.0-rc2-test", release))
        assertNull(ReleaseCheck.newerApp("1.1.0", release))
    }

    @Test fun picksTheApkForThisCpu() {
        assertEquals("https://x/arm", release.apkFor("arm64-v8a")?.url)
        assertEquals("https://x/x86", release.apkFor("x86_64")?.url)
    }
}
