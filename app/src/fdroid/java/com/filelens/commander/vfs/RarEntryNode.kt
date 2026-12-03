package com.filelens.commander.vfs

import java.io.File
import java.io.InputStream

/**
 * F-Droid build: RAR browsing is not available. The Play build uses junrar,
 * whose UnRAR licence F-Droid does not accept. RAR files are still detected by
 * their magic bytes and can be inspected and shared; they just cannot be
 * opened as a folder. Never instantiated.
 */
class RarEntryNode private constructor() : VirtualFileNode {
    override val name: String get() = error("RAR browsing is not available")
    override val path: String get() = error("RAR browsing is not available")
    override val type: NodeType get() = error("RAR browsing is not available")
    override val size: Long? get() = null
    override val lastModified: Long? get() = null
    override val isReadable: Boolean get() = false
    override val parent: VirtualFileNode? get() = null

    override suspend fun children(): List<VirtualFileNode> = emptyList()
    override suspend fun openStream(): InputStream? = null

    companion object {
        /** RAR browsing is not available in this build. */
        const val IS_SUPPORTED = false

        @Suppress("UNUSED_PARAMETER")
        suspend fun fromFile(file: File, parent: VirtualFileNode?): RarEntryNode? = null
    }
}
