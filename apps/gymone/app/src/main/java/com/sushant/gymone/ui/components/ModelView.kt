@file:kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.gymone.ui.components

import android.content.Context
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.sushant.gymone.R
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Part
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.LocalAppColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Every exercise model is one looping film in assets/models/<exercise id>.mp4, one repetition long, on the same
 * graphite background. Dropping a new file in is all it takes; without one the body picture of that muscle shows.
 */
object Models {
    private const val DIR = "models"
    const val RATIO = 0.8f
    @Volatile private var known: Set<String>? = null

    fun has(c: Context, id: String): Boolean {
        val k = known ?: c.assets.list(DIR).orEmpty().map { it.removeSuffix(".mp4") }.toSet().also { known = it }
        return id in k
    }
    fun uri(id: String) = "asset:///$DIR/$id.mp4"

    /** What happens at this moment of the repetition. */
    fun phase(id: String, p: Float): String = FILMS[id]?.steps?.let { s -> (s.firstOrNull { p < it.first } ?: s.last()).second }.orEmpty()

    fun body(id: String): Int = when (Library[id].takeIf { Library.has(id) }?.part) {
        Part.CHEST -> R.drawable.body_push
        Part.BACK -> R.drawable.body_back
        Part.SHOULDERS -> R.drawable.body_shoulders
        Part.BICEPS -> R.drawable.body_biceps
        Part.TRICEPS -> R.drawable.body_triceps
        Part.LEGS -> R.drawable.body_legs_hero
        Part.CORE -> R.drawable.body_core
        null -> when (id) {
            "arm_circles", "arm_swings", "shoulder_rolls" -> R.drawable.body_shoulders
            "leg_swings", "hip_circles", "marching" -> R.drawable.body_legs_hero
            else -> R.drawable.body_core
        }
    }

    /** Seven small pictures shared by every row; decoding one per row made the list stutter. */
    private val thumbs = java.util.concurrent.ConcurrentHashMap<Part, ImageBitmap>()
    fun thumbBitmap(c: Context, part: Part): ImageBitmap = thumbs.getOrPut(part) { ImageBitmap.imageResource(c.resources, thumb(part)) }

    private fun thumb(part: Part): Int = when (part) {
        Part.CHEST -> R.drawable.thumb_push
        Part.BACK -> R.drawable.thumb_back
        Part.SHOULDERS -> R.drawable.thumb_shoulders
        Part.BICEPS -> R.drawable.thumb_biceps
        Part.TRICEPS -> R.drawable.thumb_triceps
        Part.LEGS -> R.drawable.thumb_legs
        Part.CORE -> R.drawable.thumb_core
    }
}

/** Play state of one model, shared by the picture and its controls. */
@Stable
class ModelState {
    var playing by mutableStateOf(true)
    var slow by mutableStateOf(false)
    var progress by mutableFloatStateOf(0f)
    internal var player: ExoPlayer? = null

    fun seek(p: Float) {
        progress = p
        player?.let { if (it.duration > 0) it.seekTo((p * it.duration).toLong()) }
    }
}

@Composable
fun rememberModelState(id: String) = remember(id) { ModelState() }

/** The model (or the body picture) on graphite with the flower behind it. */
@Composable
fun ModelView(id: String, name: String, modifier: Modifier = Modifier, state: ModelState = rememberModelState(id), active: Boolean = true) {
    val c = LocalAppColors.current
    val has = Models.has(LocalContext.current, id)
    BoxWithConstraints(modifier.background(c.hero).clipToBounds().semantics { contentDescription = "$name, how it looks" }.testTag("model"), contentAlignment = Alignment.Center) {
        if (has) {
            val h = minOf(maxHeight, maxWidth / Models.RATIO * SIDE_CROP) // all of him, as large as fits
            val hero = c.hero
            Box(
                Modifier.requiredSize(DpSize(h * Models.RATIO, h)).drawWithContent {
                    drawContent()
                    // the film's own background meets the screen's without a visible edge
                    val f = Dimens.edgeFade.toPx() / 2
                    drawRect(Brush.horizontalGradient(listOf(hero, hero.copy(alpha = 0f)), 0f, f))
                    drawRect(Brush.horizontalGradient(listOf(hero.copy(alpha = 0f), hero), size.width - f, size.width))
                    drawRect(Brush.verticalGradient(listOf(hero, hero.copy(alpha = 0f)), 0f, f))
                    drawRect(Brush.verticalGradient(listOf(hero.copy(alpha = 0f), hero), size.height - f, size.height))
                },
            ) { if (active && !LocalInspectionMode.current) FilmPlayer(id, state) }
        } else {
            val flower = rememberFlower()
            Box(Modifier.requiredSize(maxHeight * 0.98f).offset(y = maxHeight * 0.08f).clip(flower).background(c.heroShape))
            val res = Models.body(id)
            Image(painterResource(res), null, Modifier.fillMaxSize().offset(y = if (res == R.drawable.body_legs_hero) Dimens.zero else maxHeight * 0.13f), contentScale = ContentScale.Fit, alignment = Alignment.TopCenter)
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun FilmPlayer(id: String, state: ModelState) {
    val ctx = LocalContext.current
    val player = remember(id) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(MediaItem.fromUri(Models.uri(id)))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            setSeekParameters(SeekParameters.EXACT)
            if (state.progress > 0f) seekTo((state.progress * (FILMS[id]?.ms ?: 0L)).toLong())
            prepare()
        }
    }
    DisposableEffect(player) {
        state.player = player
        onDispose {
            if (state.player === player) state.player = null
            player.release()
        }
    }
    LifecycleStartEffect(player, state.playing) {
        player.playWhenReady = state.playing
        onStopOrDispose { player.playWhenReady = false }
    }
    LaunchedEffect(player, state.slow) { player.setPlaybackSpeed(if (state.slow) SLOW else 1f) }
    LaunchedEffect(player, state.playing) {
        while (isActive && state.playing) {
            if (player.duration > 0) state.progress = (player.currentPosition.toFloat() / player.duration).coerceIn(0f, 1f)
            delay(FRAME_MS)
        }
    }
    AndroidView(factory = { TextureView(it).apply { isOpaque = false; player.setVideoTextureView(this) } }, modifier = Modifier.fillMaxSize(), onRelease = { player.clearVideoTextureView(it) })
}

private const val SLOW = 0.5f
private const val SIDE_CROP = 1.08f // the films have a little empty background at the sides
private const val FRAME_MS = 33L

/** Scrub through one repetition. */
@Composable
fun ModelSlider(state: ModelState, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val colors = SliderDefaults.colors(thumbColor = c.ice, activeTrackColor = c.ice, inactiveTrackColor = c.heroButton)
    val slider = remember { SliderState() }
    val at = state.progress // read here, so the handle follows the film
    SideEffect { slider.value = at }
    Slider(
        state = slider, onValueChange = { state.playing = false; state.seek(it) },
        modifier = modifier.height(Dimens.touchTarget).semantics { contentDescription = "Position in the movement" }.testTag("model_slider"),
        colors = colors,
        thumb = { Box(Modifier.size(Dimens.sliderHandle, Dimens.sliderHeight).clip(androidx.compose.foundation.shape.CircleShape).background(c.ice)) },
        track = { SliderDefaults.Track(it, colors = colors, drawStopIndicator = null, modifier = Modifier.height(Dimens.sliderTrack)) },
    )
}
