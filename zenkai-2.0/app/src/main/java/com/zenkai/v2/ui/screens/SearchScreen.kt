package com.zenkai.v2.ui.screens

import com.zenkai.v2.ui.theme.focusRing
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkai.v2.R
import com.zenkai.v2.data.MediaCardItem
import com.zenkai.v2.data.MediaKind
import com.zenkai.v2.data.SearchUiState
import com.zenkai.v2.ui.theme.ZenkaiIcons

private data class GenreOption(val id: Int?, val label: String)

private val BROWSE_GENRES = listOf(
    GenreOption(null, "Trending"),
    GenreOption(28, "Action"),
    GenreOption(12, "Adventure"),
    GenreOption(16, "Animation"),
    GenreOption(35, "Comedy"),
    GenreOption(18, "Drama"),
    GenreOption(878, "Sci-Fi"),
    GenreOption(53, "Thriller")
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SearchScreen(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onSelectKind: (MediaKind?) -> Unit = {},
    onSelectGenre: (Int?) -> Unit = {},
    onItemClick: (MediaCardItem) -> Unit,
    modifier: Modifier = Modifier,
    sharedScope: SharedTransitionScope? = null,
    animatedScope: AnimatedVisibilityScope? = null
) {
    val focusManager = LocalFocusManager.current
    Column(
        modifier = modifier.fillMaxSize().wrapContentWidth().widthIn(max = 1100.dp)
            .padding(top = 20.dp)
    ) {
        Text(
            text = stringResource(R.string.nav_search),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            singleLine = true,
            leadingIcon = { Icon(ZenkaiIcons.Search, contentDescription = null) },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground), onClick = { onQueryChange("") }) {
                        Icon(ZenkaiIcons.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            },
            placeholder = {
                Text(
                    text = stringResource(R.string.search_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground)
                // A TV remote must be able to leave the text field
                .onPreviewKeyEvent {
                    val direction = when {
                        it.key == Key.DirectionDown -> FocusDirection.Down
                        it.key == Key.DirectionUp -> FocusDirection.Up
                        it.key == Key.DirectionLeft && state.query.isEmpty() -> FocusDirection.Left
                        else -> return@onPreviewKeyEvent false
                    }
                    if (it.type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
                    true
                }
        )

        Spacer(Modifier.height(12.dp))

        // Type capsule switcher (All / Anime / Movies / Series)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                null to R.string.label_all,
                MediaKind.ANIME to R.string.nav_anime,
                MediaKind.MOVIE to R.string.nav_movies,
                MediaKind.SERIES to R.string.nav_series
            ).forEach { (kind, labelRes) ->
                val selected = state.selectedKind == kind
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .focusRing(CircleShape, MaterialTheme.colorScheme.onBackground)
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { onSelectKind(kind) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(labelRes),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (state.selectedKind != MediaKind.ANIME && state.query.trim().length < 2) {
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(BROWSE_GENRES, key = { it.label }) { g ->
                    FilterChip(
                        modifier = Modifier.focusRing(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.onBackground),
                        selected = state.selectedGenreId == g.id,
                        onClick = { onSelectGenre(g.id) },
                        label = { Text(g.label, maxLines = 1) }
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        when {
            state.isSearching -> LoadingState()
            state.results.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(32.dp)
                    ) {
                    Icon(ZenkaiIcons.Search, null, Modifier.size(40.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        textAlign = TextAlign.Center,
                        text = if (state.query.trim().length < 2) stringResource(R.string.search_empty)
                        else stringResource(R.string.search_no_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    }
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 128.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.results, key = { "${it.kind}_${it.id}" }) { item ->
                        PosterCard(
                            item = item,
                            onClick = { onItemClick(item) },
                            sharedScope = sharedScope,
                            animatedScope = animatedScope
                        )
                    }
                }
            }
        }
    }
}
