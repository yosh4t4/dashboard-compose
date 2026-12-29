package local.dashboard.data

import java.io.File

/** Small files in the app's private folder. A half-written file never replaces a good one. */
class Store(private val folder: File) {
    init { folder.mkdirs() }

    fun read(name: String): ByteArray? = runCatching { File(folder, name).takeIf(File::exists)?.readBytes() }.getOrNull()

    fun write(name: String, data: ByteArray) {
        runCatching {
            val part = File(folder, "$name.part")
            part.writeBytes(data)
            part.renameTo(File(folder, name))
        }
    }

    fun keepOnly(names: Set<String>) {
        folder.listFiles()?.forEach { if (it.name !in names) it.delete() }
    }
}
