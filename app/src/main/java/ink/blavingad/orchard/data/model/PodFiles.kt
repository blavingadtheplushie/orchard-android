package ink.blavingad.orchard.data.model

import kotlinx.serialization.Serializable

/** File manager API, introduced by Orchard's web Files tab. */
@Serializable
data class PodFileEntry(
    val name: String,
    val kind: String,
    val size: Long? = null,
    val mtime: Long? = null,
    val mode: String? = null,
    val owner: String? = null,
    val group: String? = null,
    val target: String? = null,
    val linkTo: String? = null,
) {
    val isDirectory: Boolean get() = kind == "dir"
    val isFile: Boolean get() = kind == "file"
}

@Serializable
data class PodFileMount(
    val path: String,
    val volume: String? = null,
    val type: String? = null,
    val readOnly: Boolean = false,
    val claim: String? = null,
)

@Serializable
data class PodFileListing(
    val path: String = "/",
    val writable: Boolean = false,
    val truncated: Boolean = false,
    val entries: List<PodFileEntry> = emptyList(),
    val mounts: List<PodFileMount> = emptyList(),
)

@Serializable
data class PodFileContent(
    val path: String,
    val size: Long = 0,
    val mtime: Long? = null,
    val binary: Boolean = false,
    val truncated: Boolean = false,
    val content: String? = null,
)

@Serializable
data class PodFileWrite(
    val content: String,
    val expectedMtime: Long? = null,
)
