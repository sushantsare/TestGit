package com.sushant.chatone.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.sushant.chatone.R

fun Problem.res(): Int = when (this) {
    Problem.NETWORK -> R.string.err_network
    Problem.WRONG_LOGIN -> R.string.err_wrong_login
    Problem.EMAIL_TAKEN -> R.string.err_email_taken
    Problem.WEAK_PASSWORD -> R.string.err_weak_password
    Problem.EMAIL_NOT_CONFIRMED -> R.string.err_email_not_confirmed
    Problem.USERNAME_TAKEN -> R.string.err_username_taken
    Problem.USERNAME_COOLDOWN -> R.string.err_username_cooldown
    Problem.BLOCKED -> R.string.err_blocked
    Problem.BAD_LINK -> R.string.err_bad_link
    Problem.GROUP_FULL -> R.string.err_group_full
    Problem.NOT_ALLOWED -> R.string.err_not_allowed
    Problem.UNKNOWN -> R.string.err_unknown
}

/** Short, plain messages for each [Problem] (never a raw error). */
@Composable
fun problemTexts(): (Problem) -> String {
    val ctx = LocalContext.current
    return { ctx.getString(it.res()) }
}
