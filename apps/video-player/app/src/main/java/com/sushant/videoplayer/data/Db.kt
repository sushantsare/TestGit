package com.sushant.videoplayer.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

/** A video found on the phone (cache of MediaStore + file system), so the library opens instantly. */
@Entity(tableName = "videos", indices = [Index("folder"), Index("dateAdded")])
data class VideoEntity(
    @PrimaryKey val path: String,
    val uri: String,
    val folder: String, // parent folder path
    val title: String, // file name without extension
    val fileName: String,
    val durationMs: Long,
    val size: Long,
    val width: Int,
    val height: Int,
    val dateAdded: Long, // epoch ms
    val mediaId: Long,
)

/** Where each video stopped, and whether it was watched. Keyed by a stable key (file path, URL or smb:// path). */
@Entity(tableName = "play_state", indices = [Index("lastPlayedAt")])
data class PlayStateEntity(
    @PrimaryKey val key: String,
    val title: String,
    val uri: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastPlayedAt: Long,
    val watched: Boolean,
    val speed: Float = 1f,
    val audioTrack: String = "",
    val subtitleTrack: String = "",
)

/** Folder options: course mode and remembered speed. */
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val path: String,
    val isCourse: Boolean = false,
    val speed: Float = 0f, // 0 = not remembered
    val hidden: Boolean = false, // excluded from the library
)

@Entity(tableName = "bookmarks", indices = [Index("videoKey")])
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val videoKey: String,
    val videoTitle: String,
    val folder: String,
    val positionMs: Long,
    val note: String,
    val createdAt: Long,
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)

@Entity(tableName = "playlist_items", primaryKeys = ["playlistId", "videoKey"], indices = [Index("playlistId")])
data class PlaylistItemEntity(
    val playlistId: Long,
    val videoKey: String,
    val title: String,
    val uri: String,
    val position: Int,
)

@Entity(tableName = "url_history")
data class UrlHistoryEntity(
    @PrimaryKey val url: String,
    val title: String,
    val lastPlayedAt: Long,
)

/** A Windows shared folder. The password is stored encrypted with a key kept in Android Keystore. */
@Entity(tableName = "smb_servers")
data class SmbServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val host: String,
    val share: String,
    val username: String,
    val passwordEnc: String,
    val savePassword: Boolean,
)

/** Tabs the user made (name, icon, colour). Which tabs are in the bar is stored in settings. */
@Entity(tableName = "custom_tabs")
data class CustomTabEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String,
    val color: Int,
    val courseView: Boolean,
)

@Entity(tableName = "tab_items", primaryKeys = ["tabId", "kind", "ref"], indices = [Index("tabId")])
data class TabItemEntity(
    val tabId: Long,
    val kind: String, // VIDEO | FOLDER | PLAYLIST
    val ref: String, // video path, folder path or playlist id
    val title: String,
    val addedAt: Long,
)

/** A video moved into the Private folder (app-private storage, out of the Gallery). */
@Entity(tableName = "private_items")
data class PrivateItemEntity(
    @PrimaryKey val privatePath: String,
    val originalPath: String,
    val title: String,
    val durationMs: Long,
    val size: Long,
    val addedAt: Long,
)

@Dao
interface VideoDao {
    // ---------- library
    @Query("SELECT * FROM videos")
    suspend fun allVideos(): List<VideoEntity>

    @Query("SELECT * FROM videos")
    fun videosFlow(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE path = :path")
    suspend fun video(path: String): VideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putVideos(v: List<VideoEntity>)

    @Query("DELETE FROM videos WHERE path IN (:paths)")
    suspend fun deleteVideos(paths: List<String>)

    @Query("DELETE FROM videos")
    suspend fun clearVideos()

    // ---------- play state
    @Query("SELECT * FROM play_state")
    fun statesFlow(): Flow<List<PlayStateEntity>>

    @Query("SELECT * FROM play_state WHERE `key` = :key")
    suspend fun state(key: String): PlayStateEntity?

    @Query("SELECT * FROM play_state WHERE positionMs > 0 AND watched = 0 ORDER BY lastPlayedAt DESC LIMIT :n")
    suspend fun continueList(n: Int): List<PlayStateEntity>

    @Query("SELECT * FROM play_state ORDER BY lastPlayedAt DESC LIMIT 1")
    suspend fun lastPlayed(): PlayStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putState(s: PlayStateEntity)

    @Query("UPDATE play_state SET watched = :w WHERE `key` = :key")
    suspend fun setWatched(key: String, w: Boolean)

    @Query("DELETE FROM play_state")
    suspend fun clearHistory()

    @Query("UPDATE play_state SET `key` = :newKey, uri = :newUri, title = :title WHERE `key` = :oldKey")
    suspend fun moveState(oldKey: String, newKey: String, newUri: String, title: String)

    // ---------- folders
    @Query("SELECT * FROM folders")
    fun foldersFlow(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE path = :p")
    suspend fun folder(p: String): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putFolder(f: FolderEntity)

    // ---------- bookmarks
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun bookmarksFlow(): Flow<List<BookmarkEntity>>

    @Query("SELECT COUNT(*) FROM bookmarks")
    suspend fun bookmarkCount(): Int

    @Query("SELECT * FROM bookmarks WHERE videoKey = :key ORDER BY positionMs")
    fun bookmarksFor(key: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE folder = :folder ORDER BY videoTitle, positionMs")
    suspend fun bookmarksInFolder(folder: String): List<BookmarkEntity>

    @Insert suspend fun addBookmark(b: BookmarkEntity): Long

    @Update suspend fun updateBookmark(b: BookmarkEntity)

    @Delete suspend fun deleteBookmark(b: BookmarkEntity)

    @Query("UPDATE bookmarks SET videoKey = :newKey, videoTitle = :title, folder = :folder WHERE videoKey = :oldKey")
    suspend fun moveBookmarks(oldKey: String, newKey: String, title: String, folder: String)

    // ---------- playlists
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun playlistsFlow(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_items ORDER BY position")
    fun playlistItemsFlow(): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :id ORDER BY position")
    suspend fun playlistItems(id: Long): List<PlaylistItemEntity>

    @Insert suspend fun addPlaylist(p: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    suspend fun renamePlaylist(id: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("DELETE FROM playlist_items WHERE playlistId = :id")
    suspend fun clearPlaylist(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putPlaylistItems(items: List<PlaylistItemEntity>)

    @Query("DELETE FROM playlist_items WHERE playlistId = :id AND videoKey = :key")
    suspend fun removeFromPlaylist(id: Long, key: String)

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_items WHERE playlistId = :id")
    suspend fun maxPos(id: Long): Int

    // ---------- url history
    @Query("SELECT * FROM url_history ORDER BY lastPlayedAt DESC LIMIT 20")
    fun urlsFlow(): Flow<List<UrlHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putUrl(u: UrlHistoryEntity)

    @Query("DELETE FROM url_history WHERE url = :url")
    suspend fun deleteUrl(url: String)

    // ---------- smb
    @Query("SELECT * FROM smb_servers ORDER BY name")
    fun serversFlow(): Flow<List<SmbServerEntity>>

    @Query("SELECT * FROM smb_servers WHERE id = :id")
    suspend fun server(id: Long): SmbServerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putServer(s: SmbServerEntity): Long

    @Query("DELETE FROM smb_servers WHERE id = :id")
    suspend fun deleteServer(id: Long)

    // ---------- tabs
    @Query("SELECT * FROM custom_tabs")
    fun tabsFlow(): Flow<List<CustomTabEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putTab(t: CustomTabEntity): Long

    @Query("DELETE FROM custom_tabs WHERE id = :id")
    suspend fun deleteTab(id: Long)

    @Query("SELECT * FROM tab_items ORDER BY addedAt DESC")
    fun tabItemsFlow(): Flow<List<TabItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putTabItem(t: TabItemEntity)

    @Query("DELETE FROM tab_items WHERE tabId = :tabId AND kind = :kind AND ref = :ref")
    suspend fun removeTabItem(tabId: Long, kind: String, ref: String)

    @Query("DELETE FROM tab_items WHERE tabId = :tabId")
    suspend fun clearTabItems(tabId: Long)

    @Query("UPDATE tab_items SET ref = :newRef, title = :title WHERE kind = 'VIDEO' AND ref = :oldRef")
    suspend fun moveTabRefs(oldRef: String, newRef: String, title: String)

    // ---------- private
    @Query("SELECT * FROM private_items ORDER BY addedAt DESC")
    fun privateFlow(): Flow<List<PrivateItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putPrivate(p: PrivateItemEntity)

    @Query("DELETE FROM private_items WHERE privatePath = :p")
    suspend fun deletePrivate(p: String)
}

@Database(
    entities = [VideoEntity::class, PlayStateEntity::class, FolderEntity::class, BookmarkEntity::class, PlaylistEntity::class,
        PlaylistItemEntity::class, UrlHistoryEntity::class, SmbServerEntity::class, CustomTabEntity::class, TabItemEntity::class,
        PrivateItemEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class VpDb : RoomDatabase() {
    abstract fun dao(): VideoDao

    companion object {
        fun build(context: Context, name: String = "videoplayer.db"): VpDb =
            Room.databaseBuilder(context, VpDb::class.java, name).build()
    }
}
