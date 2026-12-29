package com.example

import com.example.data.security.AccountImageFiles
import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Assume.assumeNoException
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AccountImageFilesTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun acceptsOnlyExistingImageOfTheRequestedAccountAndKind() {
        val account = temp.newFolder("account")
        val other = temp.newFolder("other")
        val logo = File(account, "stream_logo_test.jpg").apply { writeText("test") }
        val background = File(account, "stage_bg_test.jpg").apply { writeText("test") }
        val foreign = File(other, "stream_logo_test.jpg").apply { writeText("test") }
        assertEquals(logo.canonicalFile, AccountImageFiles.owned(account, logo.absolutePath, "stream_logo"))
        assertNull(AccountImageFiles.owned(account, foreign.absolutePath, "stream_logo"))
        assertNull(AccountImageFiles.owned(account, background.absolutePath, "stream_logo"))
        assertNull(AccountImageFiles.owned(account, File(account, "stream_logo_missing.jpg").absolutePath, "stream_logo"))
    }

    @Test fun acceptsDirectoryAliasButRejectsFileSymlink() {
        val account = temp.newFolder("account")
        val actual = File(account, "stream_logo_real.jpg").apply { writeText("test") }
        val directoryAlias = File(temp.root, "alias")
        val fileAlias = File(account, "stream_logo_link.jpg")
        try {
            Files.createSymbolicLink(directoryAlias.toPath(), account.toPath())
            Files.createSymbolicLink(fileAlias.toPath(), actual.toPath())
        } catch (e: Exception) { assumeNoException(e) }
        assertEquals(actual.canonicalFile, AccountImageFiles.owned(account, File(directoryAlias, actual.name).absolutePath, "stream_logo"))
        assertNull(AccountImageFiles.owned(account, fileAlias.absolutePath, "stream_logo"))
    }
}
