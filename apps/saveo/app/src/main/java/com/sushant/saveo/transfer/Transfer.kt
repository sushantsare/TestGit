package com.sushant.saveo.transfer

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.sushant.saveo.data.SavedItem
import org.json.JSONArray
import org.json.JSONObject

/** Builds the one-tap "send everything to SaveOne" intent. SaveOne checks that Saveo started it. */
object Transfer {
    const val SAVEONE_PKG = "com.sushant.saveone"
    const val ACTION = "com.sushant.saveone.action.IMPORT_SAVEO"
    const val EXTRA_ITEMS = "com.sushant.saveone.extra.ITEMS"

    fun installed(ctx: Context) = runCatching { ctx.packageManager.getPackageInfo(SAVEONE_PKG, 0); true }.getOrDefault(false)

    fun uriFor(ctx: Context, id: Long): Uri = Uri.parse("content://${ctx.packageName}.transfer/item/$id")

    fun intent(ctx: Context, items: List<SavedItem>): Intent? {
        if (items.isEmpty()) return null
        val uris = items.map { uriFor(ctx, it.id) }
        val meta = JSONArray()
        items.forEach {
            meta.put(JSONObject().put("name", it.originalName).put("kind", it.kind).put("mime", it.mime).put("source", it.source)
                .put("matchKey", it.matchKey).put("savedAt", it.savedAt).put("statusTime", it.statusTime).put("durationMs", it.durationMs)
                .put("inGallery", it.visible))
        }
        val clip = ClipData.newRawUri("saves", uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        return Intent(ACTION).setPackage(SAVEONE_PKG).apply {
            clipData = clip
            putExtra(EXTRA_ITEMS, meta.toString())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
