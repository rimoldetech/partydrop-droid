package tech.rimolde.partydrop.core

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SharePathRulesTest {
    private val own = listOf("/data/user/0/tech.rimolde.partydrop", "/data/user/0/tech.rimolde.partydrop/files")

    @Test fun allowsOrdinaryFolders() {
        assertNull(SharePathRules.problem("/storage/emulated/0/partydrop", own))
        assertNull(SharePathRules.problem("/storage/1A2B-3C4D/Music", own))
        assertNull(SharePathRules.problem("/storage/emulated/0/Download/", own))
    }

    @Test fun refusesTheAppsOwnStorage() {
        assertNotNull(SharePathRules.problem("/data/user/0/tech.rimolde.partydrop/files/pdd", own))
        assertNotNull(SharePathRules.problem("/data/user/0/tech.rimolde.partydrop", own))
    }

    @Test fun refusesAndroidData() {
        assertNotNull(SharePathRules.problem("/storage/emulated/0/Android/data", own))
        assertNotNull(SharePathRules.problem("/storage/emulated/0/Android/obb/x", own))
    }

    @Test fun refusesWhatCopypartyCantRead() {
        assertNotNull(SharePathRules.problem("", own))
        assertNotNull(SharePathRules.problem("relative/path", own))
        assertNotNull(SharePathRules.problem("/storage/emulated/0/two  #spaces", own))
        assertNotNull(SharePathRules.problem("/storage/emulated/0/dollar\${x}", own))
        assertNotNull(SharePathRules.problem("/storage/emulated/0/trailing ", own))
    }
}
