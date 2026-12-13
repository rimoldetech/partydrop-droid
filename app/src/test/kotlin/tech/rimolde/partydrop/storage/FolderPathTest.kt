package tech.rimolde.partydrop.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderPathTest {
    @Test fun internalStorage() {
        assertEquals("/storage/emulated/0/partydrop", FolderPath.fromDocumentId("primary:partydrop"))
        assertEquals("/storage/emulated/0", FolderPath.fromDocumentId("primary:"))
        assertEquals("/storage/emulated/0/Download/x", FolderPath.fromDocumentId("primary:Download/x/"))
    }

    @Test fun sdCard() = assertEquals("/storage/1A2B-3C4D/Music", FolderPath.fromDocumentId("1A2B-3C4D:Music"))

    @Test fun refusesOtherProviders() {
        assertNull(FolderPath.fromDocumentId("home:Documents"))
        assertNull(FolderPath.fromDocumentId("nonsense"))
    }
}
