/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import `in`.melo.presentation.components.RowSlot
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.YouTubeExploreCategory
import `in`.melo.presentation.components.LocalSourceBadges
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.components.SmartImageListTargetSize
import `in`.melo.presentation.components.SourceBadge
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.screens.searchHistoryLine
import `in`.melo.presentation.screens.searchHistorySource
import `in`.melo.sharedui.components.longPressMenuClickable

/** Search before anything is typed: what was opened lately, then the moods and genres to browse. */
@Composable
internal fun GoogleSearchIdle(
    history: List<Music>,
    browse: List<YouTubeExploreCategory>,
    onOpen: (Music) -> Unit,
    onDelete: (Music) -> Unit,
    onClearAll: () -> Unit,
    onBrowse: (YouTubeExploreCategory) -> Unit,
    onBrowseAll: () -> Unit,
    bottomPadding: Dp,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding)) {
        if (history.isNotEmpty()) {
            item(key = "history_title") {
                GoogleSectionHeader(stringResource(R.string.search_recent_searches), contentPadding = PaddingValues(start = GoogleTokens.Edge, end = 4.dp)) {
                    TextButton(onClearAll) { Text(stringResource(R.string.search_action_clear_all)) }
                }
            }
            itemsIndexed(history, key = { _, item -> "history_${item.kind}_${item.id}" }, contentType = { _, _ -> "search_history" }) { index, item ->
                RowSlot(index, history.size, Modifier.animateItem()) {
                    val source = searchHistorySource(item).takeIf { LocalSourceBadges.current }
                    GoogleArtworkRow(
                        title = item.title, subtitle = searchHistoryLine(item), image = item.imageUrl, onClick = { onOpen(item) },
                        round = item.kind == MusicKind.Artist,
                        badge = source?.let { { SourceBadge(it) } },
                    ) {
                        IconButton({ onDelete(item) }) {
                            Icon(MeloIcons.Close, stringResource(R.string.search_cd_delete_search_history_item), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (browse.isNotEmpty()) {
            item(key = "browse_title") {
                GoogleSectionHeader(stringResource(R.string.explore_title), Modifier.padding(top = if (history.isEmpty()) 0.dp else GoogleTokens.Edge), onOpen = onBrowseAll)
            }
            item(key = "browse") {
                GoogleColourTiles(browse, { it.title }, onBrowse, Modifier.padding(top = 4.dp), minHeight = 72.dp)
            }
        }
    }
}

/** The closest match, on the page's one coloured card. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GoogleTopResult(
    title: String,
    subtitle: String,
    image: Any?,
    round: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onMenu: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = GoogleTokens.Edge).clip(GoogleTokens.Large).background(scheme.primaryContainer)
            .longPressMenuClickable(onClick = onOpen, onLongClick = onMenu)
            .padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmartImage(image, contentDescription = null, targetSize = SmartImageListTargetSize,
            shape = if (round) GoogleTokens.Round else GoogleTokens.Tile, modifier = Modifier.size(80.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.search_top_result), style = MaterialTheme.typography.labelMedium, color = scheme.onPrimaryContainer)
            Text(title, style = MaterialTheme.typography.titleLarge, color = scheme.onPrimaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = scheme.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledIconButton(onPlay, modifier = Modifier.size(56.dp), shapes = IconButtonShapes(GoogleTokens.Tile, GoogleTokens.Cover)) {
                Icon(MeloIcons.PlayArrow, stringResource(R.string.common_play))
            }
            IconButton(onMenu) { Icon(MeloIcons.MoreVert, stringResource(R.string.common_more_options_for, title), tint = scheme.onPrimaryContainer) }
        }
    }
}
