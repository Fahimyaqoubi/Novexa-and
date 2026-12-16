package com.fahimyaqoobisam.ir

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.nio.file.Files

class CoreTest {
    @Test fun ansiBackspaceAndColor() {
        assertEquals("ac", Ansi.parse("a\u001B[31mb\u001B[0m\bc").text)
    }
    @Test fun sandboxBlocksTraversal() {
        val fm = FileManager(Files.createTempDirectory("fm").toFile())
        try { fm.file("../x"); fail("expected failure") } catch (e: IllegalArgumentException) {}
        assertEquals(true, fm.file("a/b").path.contains("a"))
    }
}
