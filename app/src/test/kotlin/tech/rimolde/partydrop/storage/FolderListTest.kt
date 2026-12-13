package tech.rimolde.partydrop.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FolderListTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun listsOnlyFoldersAtoZ() {
        val root = tmp.root
        listOf("b", "A", "c", ".hidden").forEach { root.resolve(it).mkdir() }
        root.resolve("file.txt").writeText("x")
        assertEquals(listOf(".hidden", "A", "b", "c"), FolderList.subfolders(root)!!.map { it.name })
    }

    @Test fun nullWhenItCantBeListed() = assertNull(FolderList.subfolders(tmp.root.resolve("missing")))

    @Test fun newFolderNames() {
        val root = tmp.root
        root.resolve("taken").mkdir()
        assertNull(FolderList.newFolderProblem("partydrop", root))
        assertNotNull(FolderList.newFolderProblem("", root))
        assertNotNull(FolderList.newFolderProblem("..", root))
        assertNotNull(FolderList.newFolderProblem("a/b", root))
        assertNotNull(FolderList.newFolderProblem(" padded", root))
        assertNotNull(FolderList.newFolderProblem("taken", root))
    }
}
