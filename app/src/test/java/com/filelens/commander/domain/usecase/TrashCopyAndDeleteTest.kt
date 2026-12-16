package com.filelens.commander.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TrashCopyAndDeleteTest {

    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun `moves an empty folder`() {
        val source = tmp.newFolder("Empty")
        val target = File(tmp.root, "trash/1_Empty").apply { parentFile!!.mkdirs() }
        assertTrue(TrashUseCase.copyAndDelete(source, target))
        assertFalse(source.exists())
        assertTrue(target.isDirectory)
    }

    @Test
    fun `moves a folder with files`() {
        val source = tmp.newFolder("Photos")
        File(source, "a.jpg").writeText("a")
        File(source, "sub").mkdirs()
        File(source, "sub/b.jpg").writeText("b")
        val target = File(tmp.root, "trash/1_Photos").apply { parentFile!!.mkdirs() }
        assertTrue(TrashUseCase.copyAndDelete(source, target))
        assertFalse(source.exists())
        assertEquals("b", File(target, "sub/b.jpg").readText())
    }

    @Test
    fun `moves a file`() {
        val source = tmp.newFile("note.txt").apply { writeText("hi") }
        val target = File(tmp.root, "trash/1_note.txt").apply { parentFile!!.mkdirs() }
        assertTrue(TrashUseCase.copyAndDelete(source, target))
        assertFalse(source.exists())
        assertEquals("hi", target.readText())
    }
}
