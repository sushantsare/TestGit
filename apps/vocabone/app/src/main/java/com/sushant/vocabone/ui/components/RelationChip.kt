package com.sushant.vocabone.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sushant.vocabone.R
import com.sushant.vocabone.ui.theme.LocalSemanticColors
import com.sushant.vocabone.ui.theme.LocalSpacing

enum class Relation { SYN, ANT }

/**
 * Display chip for a synonym/antonym. Icon carries the meaning too (drag_handle "=" for synonym,
 * swap_horiz "⇄" for antonym) so colour is never the only cue. TalkBack: "Synonym: plentiful".
 * Height: spacing.chipHeight (24dp) in list rows (row is the tap target), inputChipHeight (32dp) elsewhere.
 * Rows of chips never wrap in list rows: chips that don't fit are dropped from the end (whole chips, no clipping).
 */
@Composable
fun RelationChip(text: String, relation: Relation, large: Boolean = false, modifier: Modifier = Modifier, onOpen: (() -> Unit)? = null) {
    val sem = LocalSemanticColors.current
    val sp = LocalSpacing.current
    val (bg, fg) = if (relation == Relation.SYN) sem.synContainer to sem.onSynContainer else sem.antContainer to sem.onAntContainer
    val label = stringResource(if (relation == Relation.SYN) R.string.cd_synonym else R.string.cd_antonym, text)
    // a chip that is itself a saved word opens it (chevron shown); a plain chip is display-only
    val open = if (onOpen != null) Modifier.minimumInteractiveComponentSize() else Modifier
    Row(
        modifier.then(open).height(if (large) sp.inputChipHeight else sp.chipHeight).clip(MaterialTheme.shapes.extraSmall).background(bg)
            .then(if (onOpen != null) Modifier.clickable(role = Role.Button, onClick = onOpen).testTag("chip_open_" + text.trim().lowercase()) else Modifier)
            .padding(horizontal = if (large) sp.m else sp.s).semantics(mergeDescendants = true) { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(if (relation == Relation.SYN) R.drawable.ic_drag_handle else R.drawable.ic_swap_horiz), null,
            tint = fg, modifier = Modifier.size(if (large) 16.dp else 14.dp))
        Spacer(Modifier.width(sp.xs))
        Text(text, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1, overflow = TextOverflow.Clip)
        if (onOpen != null) {
            Icon(painterResource(R.drawable.ic_chevron_right), null, tint = fg, modifier = Modifier.size(if (large) 16.dp else 14.dp))
        }
    }
}
