package com.gauthierhien.babylog

import com.gauthierhien.babylog.logic.Actions
import com.gauthierhien.babylog.store.EventRepository
import com.gauthierhien.babylog.store.FileIo
import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightEntryPoint
import com.thelightphone.sdk.LightFileShare
import com.thelightphone.toolmanager.ClientLeafNode
import com.thelightphone.toolmanager.ClientToolManifest
import com.thelightphone.toolmanager.FileBrowserSpec

@EntryPoint
object BabylogEntryPoint : LightEntryPoint {
    override fun getToolManagerManifest(): ClientToolManifest =
        ClientToolManifest(
            title = "Baby Log",
            roots = listOf(
                ClientLeafNode(
                    FileBrowserSpec(
                        label = "Baby Log",
                        // One segment only: the Tool Manager rejects paths with a slash.
                        path = EventRepository.DIR,
                        headerText = "One file per month of entries, plus your settings. " +
                            "Nothing leaves the phone except through these backups.",
                    ),
                    canBeBackedUp = true,
                ),
            ),
        )

    override suspend fun onToolManagerDataUpdate() {
        Babylog.current()?.repo?.reload()
    }
}

/** LightFileShare writes through a temporary file and an atomic rename. */
private class FileShareIo(private val share: LightFileShare) : FileIo {
    override fun read(path: String): String? = share.read(path) { it.readText() }
    override fun write(path: String, text: String) = share.writeBytes(path, text.toByteArray(Charsets.UTF_8))
    override fun delete(path: String) {
        share.delete(path)
    }
    override fun list(dir: String): List<String> = share.list(dir).filter { it.isFile }.map { it.name }
}

/** The one repository of the tool, shared by every screen. */
class Babylog private constructor(share: LightFileShare) {
    val repo = EventRepository(FileShareIo(share))
    val actions = Actions(repo)

    companion object {
        /** Keep in step with versionName in lighttool.toml. */
        const val VERSION = "0.1.0"
        const val SOURCE = "github.com/gauthierhien/babylog-app-lightos"

        @Volatile private var instance: Babylog? = null

        fun current(): Babylog? = instance

        fun get(share: LightFileShare): Babylog =
            instance ?: synchronized(this) { instance ?: Babylog(share).also { instance = it } }
    }
}
