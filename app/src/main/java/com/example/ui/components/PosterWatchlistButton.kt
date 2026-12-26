package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import com.example.ui.theme.CinemaGold

/**
 * The bookmark in the dark bottom corner of Home's posters: one tap saves to the watchlist, another takes
 * it off. A title being watched, or finished, shows its status instead, so a tap can never undo that.
 */
@Composable
fun PosterWatchlistButton(media: MediaEntity, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val status = media.getWatchStatusEnum()
    if (status.isBeyondWatchlist) return
    val saved = status == WatchStatus.PLAN_TO_WATCH
    Box(
        contentAlignment = Alignment.BottomEnd,
        modifier = modifier
            .size(40.dp) // not wider: on small phones it would reach the middle of the poster, where people tap to open it
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onToggle)
            .testTag("btn_poster_watchlist_${media.id}")
    ) {
        Icon(
            imageVector = if (saved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
            contentDescription = stringResource(if (saved) R.string.poster_remove_from_watchlist else R.string.poster_add_to_watchlist, media.title),
            tint = if (saved) CinemaGold else Color.White,
            modifier = Modifier.padding(6.dp).size(24.dp)
        )
    }
}
