package com.sushant.vidone.data

import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.fileinformation.FileStandardInformation
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.connection.Connection
import com.hierynomus.smbj.session.Session
import com.hierynomus.smbj.share.DiskShare
import java.io.IOException
import java.util.EnumSet
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class SmbEntry(val name: String, val path: String, val isDir: Boolean, val size: Long)

/** The shared folder name may include sub-folders ("Videos/Lectures"): the first part is the share. */
fun splitShare(share: String): Pair<String, String> {
    val parts = share.replace('\\', '/').trim('/').split('/', limit = 2)
    return parts[0] to parts.getOrElse(1) { "" }
}

/** Connections to Windows shared folders (SMB 2/3), kept open while in use. */
object SmbPool {
    private class Live(val client: SMBClient, val conn: Connection, val session: Session, val share: DiskShare)
    private val live = ConcurrentHashMap<Long, Live>()

    @Volatile var lookup: (suspend (Long) -> SmbServerEntity?)? = null

    /** Saved computers, kept current from the database so opening a file never waits on it. */
    @Volatile var known: Map<Long, SmbServerEntity> = emptyMap()

    /** Plain-language messages (set from resources at app start, so they can be translated). */
    @Volatile var textRemoved: String = "This computer was removed"

    @Volatile var textBadLink: String = "Bad shared folder link"

    private fun open(s: SmbServerEntity, password: String): Live {
        val client = SMBClient(SmbConfig.builder().withTimeout(20, TimeUnit.SECONDS).withSoTimeout(30, TimeUnit.SECONDS).build())
        val conn = client.connect(s.host.trim())
        val user = s.username.trim()
        val auth = if (user.isEmpty()) {
            AuthenticationContext.guest()
        } else {
            AuthenticationContext(user.substringAfter('\\'), password.toCharArray(), if (user.contains('\\')) user.substringBefore('\\') else null)
        }
        val session = conn.authenticate(auth)
        val share = session.connectShare(splitShare(s.share).first) as DiskShare
        return Live(client, conn, session, share)
    }

    @Synchronized
    fun share(s: SmbServerEntity, password: String = Vault.decrypt(s.passwordEnc)): DiskShare {
        live[s.id]?.let { if (it.conn.isConnected) return it.share else close(s.id) }
        val l = open(s, password)
        if (s.id != 0L) live[s.id] = l
        return l.share
    }

    fun close(id: Long) { live.remove(id)?.let { runCatching { it.session.close() }; runCatching { it.client.close() } } }

    /** Test a connection with typed details. Returns the number of entries in the folder, or throws with a plain message. */
    fun test(s: SmbServerEntity, password: String): Int {
        val l = try { open(s.copy(id = 0), password) } catch (e: Exception) { throw IOException(plain(e)) }
        try { return list(l.share, splitShare(s.share).second).size } finally { runCatching { l.session.close() }; runCatching { l.client.close() } }
    }

    fun list(share: DiskShare, path: String): List<SmbEntry> =
        share.list(path.trim('/').replace('/', '\\')).filter { it.fileName != "." && it.fileName != ".." && !it.fileName.startsWith(".") }
            .map {
                val isDir = (it.fileAttributes and 0x10L) != 0L
                val p = if (path.trim('/').isEmpty()) it.fileName else path.trim('/') + "/" + it.fileName
                SmbEntry(it.fileName, p, isDir, it.endOfFile)
            }
            .filter { it.isDir || Scanner.isVideo(it.name) || Scanner.isSubtitle(it.name) }
            .sortedWith(compareBy<SmbEntry>({ !it.isDir }, { it.name.lowercase() }))

    fun plain(e: Throwable): String {
        val m = (e.message ?: e.javaClass.simpleName).lowercase()
        return when {
            "status_logon_failure" in m || "logon" in m -> "Wrong username or password."

            "bad_network_name" in m -> "That shared folder name doesn't exist on the computer."

            "access_denied" in m -> "The computer refused access to this folder."

            "timeout" in m || "timed out" in m || "unreachable" in m || "no route" in m || "connect" in m ->
                "Can't reach the computer. Check it's on, on the same Wi-Fi, and file sharing is turned on."

            else -> "Couldn't connect: ${e.message ?: "unknown error"}"
        }
    }

    /** smb://<serverId>/<path inside the share> */
    fun uri(serverId: Long, path: String): Uri = ("smb://$serverId/" + Uri.encode(path, "/")).toUri()
}

/** Streams a video from a Windows shared folder into the player, with seeking. */
@UnstableApi
class SmbDataSource : BaseDataSource(true) {
    private var file: com.hierynomus.smbj.share.File? = null
    private var uri: Uri? = null
    private var pos = 0L
    private var remaining = 0L
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)
        val id = dataSpec.uri.host?.toLongOrNull() ?: throw IOException(SmbPool.textBadLink)
        // normally served from the in-memory list; the database is only read if the list hasn't loaded yet
        val server = SmbPool.known[id]
            ?: kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { SmbPool.lookup?.invoke(id) }
            ?: throw IOException(SmbPool.textRemoved)
        val share = try { SmbPool.share(server) } catch (e: Exception) { throw IOException(SmbPool.plain(e)) }
        val path = dataSpec.uri.path.orEmpty().trim('/').let { Uri.decode(it) }
        val base = splitShare(server.share).second
        val full = (if (base.isEmpty() || path.startsWith(base)) path else "$base/$path").replace('/', '\\')
        val f = share.openFile(full, EnumSet.of(AccessMask.GENERIC_READ), null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null)
        file = f
        val size = f.getFileInformation(FileStandardInformation::class.java).endOfFile
        pos = dataSpec.position
        remaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else size - pos
        if (remaining < 0) throw IOException("Seek past end of file")
        opened = true
        transferStarted(dataSpec)
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        val f = file ?: return C.RESULT_END_OF_INPUT
        val want = minOf(length.toLong(), remaining).toInt()
        val n = f.read(buffer, pos, offset, want)
        if (n <= 0) return C.RESULT_END_OF_INPUT
        pos += n; remaining -= n
        bytesTransferred(n)
        return n
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        runCatching { file?.close() }
        file = null
        if (opened) { opened = false; transferEnded() }
    }
}

/** Uses the SMB source for smb:// links and the normal one (files, content://, http, https) for everything else. */
@UnstableApi
class SchemeDataSource(private val normal: DataSource) : DataSource by normal {
    private var active: DataSource = normal
    override fun open(dataSpec: DataSpec): Long {
        active = if (dataSpec.uri.scheme == "smb") SmbDataSource() else normal
        return active.open(dataSpec)
    }
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = active.read(buffer, offset, length)
    override fun getUri(): Uri? = active.uri
    override fun getResponseHeaders(): Map<String, List<String>> = active.responseHeaders
    override fun close() { active.close(); active = normal }
}

@UnstableApi
class SchemeDataSourceFactory(private val normal: DataSource.Factory) : DataSource.Factory {
    override fun createDataSource(): DataSource = SchemeDataSource(normal.createDataSource())
}
