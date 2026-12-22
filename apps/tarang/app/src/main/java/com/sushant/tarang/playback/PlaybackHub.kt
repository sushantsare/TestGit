package com.sushant.tarang.playback

import kotlinx.coroutines.flow.MutableStateFlow

/** Small shared state between the playback service and the screens (same process). */
class PlaybackHub {
    /** Shuffle on/off. Shuffle really reorders the queue (current song first), so Up next always shows what plays. */
    val shuffle = MutableStateFlow(false)
    /** "Bollywood" in "Playing from folder · Bollywood". */
    val contextKind = MutableStateFlow("Folder")
    val contextLabel = MutableStateFlow("")
    /** Sleep timer: wall-clock end, or 0. */
    val sleepEndsAt = MutableStateFlow(0L)
    /** Sleep after songs: how many songs still play to their end, this one included; 0 = off. Skipped songs don't count. */
    val sleepSongs = MutableStateFlow(0)
    val sleepFade = MutableStateFlow(true)
    /** What was chosen for the running timer: minutes (30), or songs as a minus number (-3); 0 = off. */
    val sleepPick = MutableStateFlow(0)
    /** True once the user pressed play since the app started (Home hides its "Continue listening" card then). */
    val playedThisSession = MutableStateFlow(false)
    /** The volume the player is really at now, 0..1 (fades, sleep timer, crossfade); the tests read it. */
    @Volatile var volume = 1f
    /** Last error shown as a snackbar (e.g. a file that can't be played). */
    val error = MutableStateFlow<String?>(null)
    /** Set while the playback service runs. */
    @Volatile var files: FileGuard? = null
}

/** Told before and after a song's file is rewritten, so the player never reads a half-written file. Main thread only. */
interface FileGuard {
    fun before(id: Long)
    /** [song] = the song as it is now (new title, cover …), or null when nothing changed. */
    fun after(id: Long, song: com.sushant.tarang.data.Song?)
}

object Cmd {
    const val LIKE = "tarang.LIKE"
    const val SHUFFLE = "tarang.SHUFFLE"
    const val REPEAT = "tarang.REPEAT"
    const val SLEEP = "tarang.SLEEP"                   // args "minutes" (0 = cancel), "songs", "fade"; with "fadeOnly" the running timer keeps counting
    const val END_QUEUE = "tarang.END_QUEUE"
    const val CONTEXT = "tarang.CONTEXT"               // args "kind", "label"
    const val CLEAR_QUEUE = "tarang.CLEAR_QUEUE"       // removes everything except the song playing now
    const val SET_SHUFFLE = "tarang.SET_SHUFFLE"       // arg "mode": "toggle" | "apply" (shuffle the new list) | "off" (forget shuffle, keep order)
}
