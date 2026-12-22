package com.sushant.chatone.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sushant.chatone.App
import com.sushant.chatone.data.AccountState
import com.sushant.chatone.data.ChatListItem
import com.sushant.chatone.data.Settings
import com.sushant.chatone.data.ThemeMode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** App-wide state. Saves run in viewModelScope (never a dialog's scope, which dies on dismiss). */
class AppVm(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    val repo = app.repo

    val settings: StateFlow<Settings> = app.settings.flow
        .stateIn(viewModelScope, SharingStarted.Eagerly, app.settings.state.value ?: Settings())

    val account: StateFlow<AccountState> = repo.account
    val online: StateFlow<Boolean> = repo.online
    val signedOutElsewhere: StateFlow<Boolean> = repo.signedOutElsewhere

    val chats: StateFlow<List<ChatListItem>> = repo.observeChats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())
    val requests: StateFlow<List<ChatListItem>> = repo.observeRequests()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { app.settings.setTheme(mode) }
    fun setPureBlack(on: Boolean) = viewModelScope.launch { app.settings.setPureBlack(on) }
    fun finishSetup() = viewModelScope.launch { app.settings.setSetupDone(true) }

    fun setPinned(id: String, on: Boolean) = viewModelScope.launch { repo.setPinned(id, on) }
    fun setArchived(id: String, on: Boolean) = viewModelScope.launch { repo.setArchived(id, on) }
    fun setMuted(id: String, on: Boolean) = viewModelScope.launch { repo.setMuted(id, on) }

    /** Runs [block] and turns failures into a short message for a snackbar (never a raw error). */
    fun act(onError: (Problem) -> Unit, onDone: () -> Unit = {}, block: suspend () -> Unit) = viewModelScope.launch {
        runCatching { block() }.onSuccess { onDone() }.onFailure { onError(Problem.of(it)) }
    }

    private companion object { const val STOP_MS = 5_000L }
}

/** Errors the screens know how to explain. */
enum class Problem {
    NETWORK, WRONG_LOGIN, EMAIL_TAKEN, WEAK_PASSWORD, EMAIL_NOT_CONFIRMED, USERNAME_TAKEN, USERNAME_COOLDOWN,
    BLOCKED, BAD_LINK, GROUP_FULL, NOT_ALLOWED, UNKNOWN;

    companion object {
        fun of(e: Throwable): Problem {
            val msg = e.message.orEmpty()
            return when {
                e is HttpRequestException -> NETWORK
                e is AuthRestException -> when {
                    msg.contains("Invalid login", true) -> WRONG_LOGIN
                    msg.contains("already registered", true) || msg.contains("already been registered", true) -> EMAIL_TAKEN
                    msg.contains("password", true) -> WEAK_PASSWORD
                    msg.contains("not confirmed", true) -> EMAIL_NOT_CONFIRMED
                    else -> UNKNOWN
                }
                e is PostgrestRestException -> when {
                    msg.contains("USERNAME_COOLDOWN") -> USERNAME_COOLDOWN
                    e.code == "23505" -> USERNAME_TAKEN
                    msg.contains("BLOCKED") -> BLOCKED
                    msg.contains("BAD_LINK") -> BAD_LINK
                    msg.contains("GROUP_FULL") -> GROUP_FULL
                    e.code == "42501" || msg.contains("NOT_ADMIN") -> NOT_ALLOWED
                    else -> UNKNOWN
                }
                e is java.io.IOException -> NETWORK
                else -> UNKNOWN
            }
        }
    }
}

/** Username rules (unit-tested): 3–24 characters, lowercase letters, digits, dot and underscore. */
object UsernameRules {
    private val VALID = Regex("^[a-z0-9_.]{3,24}$")
    fun normalise(s: String) = s.trim().removePrefix("@").lowercase()
    fun valid(s: String) = VALID.matches(normalise(s))
}
