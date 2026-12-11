package com.sushant.pageone.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.app.Application
import android.net.Uri
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sushant.pageone.PageOneApp
import com.sushant.pageone.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MainVm(app: Application) : AndroidViewModel(app) {
    val a = app as PageOneApp
    val lib: Library = a.library
    val settings: StateFlow<Settings> = a.prefs.state
    val snackbar = SnackbarHostState()

    /** App lock: true while the lock screen should cover the app. */
    val locked = MutableStateFlow(a.prefs.state.value.appLock)
    val access = MutableStateFlow(lib.hasAllFilesAccess())
    /** Which app a shared/opened PDF came from (by its uri), e.g. "WhatsApp"; shown until it's saved on the phone. */
    val sources = androidx.compose.runtime.mutableStateMapOf<String, String>()

    init {
        if (access.value) lib.scan()
    }

    fun update(block: (Settings) -> Settings) = a.prefs.update(block)

    fun refreshAccess() {
        val now = lib.hasAllFilesAccess()
        val was = access.value
        access.value = now
        if (now && (!was || lib.pdfs.value.isEmpty())) lib.scan()
        // coming back after a while: quietly look for PDFs that arrived meanwhile (e.g. from WhatsApp)
        else if (now && System.currentTimeMillis() - settings.value.lastScan > 60_000) lib.scan()
    }

    fun message(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
        viewModelScope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(text, action, withDismissAction = false, duration = if (action != null) SnackbarDuration.Long else SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }

    fun refOf(p: PdfEntity) = DocRef.ofFile(p.path)

    fun progressOf(fp: String, pages: Int): Float? {
        if (fp.isEmpty() || pages <= 0) return null
        val pos = lib.positions.value[fp] ?: return null
        return ((pos.page + 1f) / pages).coerceIn(0f, 1f)
    }

    /** Bumped whenever Undo brings a swiped row back, so the list treats it as a new row. */
    var restoreEpoch by androidx.compose.runtime.mutableIntStateOf(0)
        private set

    fun removeRecent(r: RecentEntity) = viewModelScope.launch {
        lib.removeRecent(r.fingerprint)
        message("Removed from Recent", "Undo") { viewModelScope.launch { restoreEpoch++; lib.restoreRecent(r) } }
    }

    fun clearRecents() = viewModelScope.launch { lib.clearRecents(); message("Recent cleared") }

    fun toggleStar(ref: DocRef, fp: String, pages: Int) = viewModelScope.launch {
        val old = lib.stars.value.firstOrNull { it.fingerprint == fp }
        lib.toggleStar(ref, fp, pages)
        // unstarring can be undone, and the PDF goes back to the same place in Starred
        if (old != null) message("Removed from Starred", "Undo") { viewModelScope.launch { lib.restoreStar(old) } }
        else message("Starred")
    }

    fun toggleStarPath(p: PdfEntity) = viewModelScope.launch {
        val fp = p.fingerprint.ifEmpty { lib.fingerprintOf(p.path) }
        toggleStar(refOf(p), fp, p.pages)
    }

    fun reorderStars(list: List<StarEntity>) = viewModelScope.launch { lib.reorderStars(list) }

    fun isStarred(fp: String) = fp.isNotEmpty() && lib.stars.value.any { it.fingerprint == fp }

    companion object {
        fun readerRoute(ref: DocRef, page: Int = -1, find: String = ""): String =
            "reader?uri=${Uri.encode(ref.uri)}&path=${Uri.encode(ref.path ?: "")}&name=${Uri.encode(ref.name)}&page=$page&find=${Uri.encode(find)}"
    }
}
