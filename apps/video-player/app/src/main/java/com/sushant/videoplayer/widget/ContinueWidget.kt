package com.sushant.videoplayer.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.sushant.videoplayer.PlayerActivity
import com.sushant.videoplayer.R
import com.sushant.videoplayer.VpApp
import com.sushant.videoplayer.data.Fmt
import com.sushant.videoplayer.data.PlayStateEntity

/** Home-screen widget: the last 3 unfinished videos with progress. Tap one to continue it. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class ContinueWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as VpApp
        val list = app.repo.dao.continueList(3)
        provideContent { GlanceTheme { Content(context, list) } }
    }

    @Composable
    private fun Content(ctx: Context, list: List<PlayStateEntity>) {
        val fg = GlanceTheme.colors.onSurface
        val sub = GlanceTheme.colors.onSurfaceVariant
        Column(GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(GlanceTheme.colors.widgetBackground).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(ImageProvider(R.drawable.ic_play), contentDescription = null, modifier = GlanceModifier.size(18.dp),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary))
                Spacer(GlanceModifier.width(6.dp))
                Text(ctx.getString(R.string.continue_watching), style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold))
            }
            Spacer(GlanceModifier.height(8.dp))
            if (list.isEmpty()) {
                Text(ctx.getString(R.string.widget_empty), style = TextStyle(color = sub, fontSize = 13.sp),
                    modifier = GlanceModifier.clickable(actionStartActivity(Intent(ctx, com.sushant.videoplayer.MainActivity::class.java))))
            }
            list.forEach { s ->
                val open = actionStartActivity(Intent(ctx, PlayerActivity::class.java).setData(Uri.parse("vp://continue/" + Uri.encode(s.key)))
                    .putExtra(PlayerActivity.EXTRA_KEY, s.key))
                Column(GlanceModifier.fillMaxWidth().padding(vertical = 5.dp).clickable(open)) {
                    Text(s.title, maxLines = 1, style = TextStyle(color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                    val left = (s.durationMs - s.positionMs).coerceAtLeast(0)
                    Text(ctx.getString(R.string.time_left, Fmt.duration(left)), maxLines = 1, style = TextStyle(color = sub, fontSize = 11.sp))
                    Spacer(GlanceModifier.height(3.dp))
                    LinearProgressIndicator(progress = if (s.durationMs > 0) (s.positionMs.toFloat() / s.durationMs).coerceIn(0f, 1f) else 0f,
                        modifier = GlanceModifier.fillMaxWidth().height(4.dp), color = GlanceTheme.colors.primary, backgroundColor = GlanceTheme.colors.secondaryContainer)
                }
            }
        }
    }

    companion object {
        @Volatile private var last = 0L

        /** Called when a position is saved; at most every 20 s. */
        suspend fun refresh(context: Context, force: Boolean = false) {
            val now = System.currentTimeMillis()
            if (!force && now - last < 20_000) return
            last = now
            runCatching { ContinueWidget().updateAll(context) }
        }
    }
}

class ContinueWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ContinueWidget()
}
