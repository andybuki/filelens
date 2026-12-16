package com.filelens.commander.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test

class ShareFilesTest {

    @Test
    fun `same type is kept`() {
        assertEquals("audio/mpeg", ShareFiles.commonMimeType(listOf("audio/mpeg", "audio/mpeg")))
    }

    @Test
    fun `same family becomes a wildcard subtype`() {
        assertEquals("image/*", ShareFiles.commonMimeType(listOf("image/jpeg", "image/png")))
    }

    @Test
    fun `mixed families share as any type`() {
        assertEquals("*/*", ShareFiles.commonMimeType(listOf("image/jpeg", "application/pdf")))
    }
}
