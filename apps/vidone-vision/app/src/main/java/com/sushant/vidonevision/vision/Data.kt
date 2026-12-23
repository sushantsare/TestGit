package com.sushant.vidonevision.vision

import com.sushant.vidonevision.R

data class VFolder(val name: String, val count: Int, val size: String, val thumb: Int, val newCount: Int = 0)

data class VVideo(
    val title: String,
    val thumb: Int,
    val duration: String,
    val meta: String,
    val progress: Float = 0f,
    val watched: Boolean = false,
    val left: String = "",
    val folder: String = "",
)

data class VCourse(val name: String, val done: Int, val total: Int, val bookmarks: Int, val thumb: Int, val next: String)

data class VPlaylist(val name: String, val count: Int, val length: String, val thumbs: List<Int>)

object Sample {
    val folders = listOf(
        VFolder("Physics · Class 12", 24, "6.8 GB", R.drawable.t_physics, newCount = 2),
        VFolder("हिंदी व्याकरण", 18, "3.1 GB", R.drawable.t_hindi),
        VFolder("Maths", 31, "9.4 GB", R.drawable.t_maths),
        VFolder("WhatsApp Video", 212, "4.2 GB", R.drawable.t_fields),
        VFolder("Trips & family", 96, "11.7 GB", R.drawable.t_beach),
        VFolder("Movies", 14, "22.5 GB", R.drawable.t_space),
        VFolder("Cricket highlights", 9, "2.6 GB", R.drawable.t_cricket),
        VFolder("Download", 27, "3.3 GB", R.drawable.t_road),
    )
    const val TOTAL = "431 videos · 63.6 GB on this phone"

    val continueWatching = listOf(
        VVideo("Lecture 7 · Laws of Motion", R.drawable.t_physics, "48:10", "", 0.62f, left = "18 min left", folder = "Physics · Class 12"),
        VVideo("Interstellar", R.drawable.t_space, "2:49:03", "", 0.34f, left = "1 h 51 min left", folder = "Movies"),
        VVideo("विशेषण — पूरा अध्याय", R.drawable.t_hindi, "32:40", "", 0.81f, left = "6 min left", folder = "हिंदी व्याकरण"),
        VVideo("Northern lights timelapse", R.drawable.t_aurora, "4:12", "", 0.2f, left = "3 min left", folder = "Download"),
        VVideo("Maa's paneer masala", R.drawable.t_cooking, "11:05", "", 0.5f, left = "5 min left", folder = "Trips & family"),
    )

    val trip = listOf(
        VVideo("Goa beach at sunset", R.drawable.t_beach, "3:42", "4K · 1.2 GB", watched = true),
        VVideo("Manali — the road to Rohtang", R.drawable.t_road, "12:08", "FHD · 1.9 GB", progress = 0.4f),
        VVideo("Patna at night from the bridge", R.drawable.t_city, "2:15", "FHD · 310 MB"),
        VVideo("Rajgir forest walk", R.drawable.t_forest, "8:30", "4K · 2.4 GB", watched = true),
        VVideo("Sonepur mela concert", R.drawable.t_concert, "21:47", "HD · 880 MB"),
        VVideo("Maa's paneer masala", R.drawable.t_cooking, "11:05", "FHD · 640 MB", progress = 0.5f),
        VVideo("Nalanda fields at dusk", R.drawable.t_fields, "1:58", "FHD · 190 MB"),
        VVideo("Hills at sunrise, Darjeeling", R.drawable.t_mountains, "5:20", "4K · 1.5 GB"),
    )
    const val TRIP_TOTAL = "96 videos · 11.7 GB"

    val courses = listOf(
        VCourse("Physics · Class 12", 16, 24, 9, R.drawable.t_physics, "Lecture 17 · Electrostatics"),
        VCourse("हिंदी व्याकरण", 7, 18, 4, R.drawable.t_hindi, "पाठ 8 · क्रिया"),
        VCourse("Maths", 4, 31, 2, R.drawable.t_maths, "Lecture 5 · Integration"),
        VCourse("Chemistry", 11, 20, 6, R.drawable.t_chem, "Lecture 12 · Gas laws"),
    )

    val playlists = listOf(
        VPlaylist("Watch later", 12, "3 h 10 min", listOf(R.drawable.t_space, R.drawable.t_aurora, R.drawable.t_mountains, R.drawable.t_city)),
        VPlaylist("Revision before TRE", 8, "5 h 42 min", listOf(R.drawable.t_hindi, R.drawable.t_physics, R.drawable.t_maths, R.drawable.t_chem)),
        VPlaylist("Family", 23, "1 h 05 min", listOf(R.drawable.t_beach, R.drawable.t_cooking, R.drawable.t_fields, R.drawable.t_forest)),
        VPlaylist("Cricket best", 6, "48 min", listOf(R.drawable.t_cricket, R.drawable.t_cricket, R.drawable.t_concert, R.drawable.t_road)),
        VPlaylist("Night drive", 15, "1 h 32 min", listOf(R.drawable.t_city, R.drawable.t_road, R.drawable.t_concert, R.drawable.t_space)),
    )
}
