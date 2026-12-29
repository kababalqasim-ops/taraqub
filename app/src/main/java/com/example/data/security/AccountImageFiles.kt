package com.example.data.security

import java.io.File

/** Accept the Android app-directory alias, but never a symlink to a different file or account. */
internal object AccountImageFiles {
    fun directory(root: File, name: String): File = File(root.canonicalFile, name)

    fun owned(directory: File, path: String, prefix: String): File? =
        ownedMatching(directory, path, Regex("${Regex.escape(prefix)}_[a-zA-Z0-9-]+[.]jpg"))

    fun ownedImportTemp(directory: File, path: String): File? =
        ownedMatching(directory, path, Regex("import_[a-zA-Z0-9-]+[.]tmp"))

    private fun ownedMatching(directory: File, path: String, namePattern: Regex): File? = runCatching {
        val file = File(path)
        val canonicalDir = directory.canonicalFile
        val expectedDir = File(requireNotNull(directory.parentFile).canonicalFile, directory.name)
        if (canonicalDir != expectedDir || !file.isAbsolute ||
            !file.name.matches(namePattern) ||
            file.parentFile?.canonicalFile != canonicalDir) return null
        val expected = File(canonicalDir, file.name)
        expected.takeIf { file.canonicalFile == expected && it.isFile }
    }.getOrNull()
}
