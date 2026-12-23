@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.sushant.vidonevision.vision

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sushant.vidonevision.R

/** Search pill: only a search icon at the start, one trailing slot = Settings (§43.5 #1). */
@Composable
fun SearchTopBar(placeholder: String = "Search videos") {
    val state = rememberSearchBarState()
    AppBarWithSearch(
        state = state,
        inputField = {
            SearchBarDefaults.InputField(
                textFieldState = rememberTextFieldState(),
                searchBarState = state,
                onSearch = {},
                placeholder = { Text(placeholder) },
                leadingIcon = { Ic(R.drawable.ic_search) },
            )
        },
        actions = { GearButton() },
        windowInsets = TopInsets,
    )
}

@Composable
fun ContinueCarousel(items: List<VVideo>, modifier: Modifier = Modifier) {
    HorizontalMultiBrowseCarousel(
        state = rememberCarouselState { items.size },
        preferredItemWidth = 264.dp,
        itemSpacing = 8.dp,
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = modifier.fillMaxWidth().height(196.dp),
    ) { i ->
        val v = items[i]
        val info = carouselItemDrawInfo
        Box(Modifier.fillMaxSize().maskClip(MaterialTheme.shapes.extraLarge)) {
            Image(painterResource(v.thumb), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f)),
                ),
            )
            Column(
                Modifier.align(Alignment.BottomStart).padding(14.dp).graphicsLayer {
                    val span = (info.maxSize - info.minSize).coerceAtLeast(1f)
                    alpha = ((info.size - info.minSize) / span * 1.6f - 0.6f).coerceIn(0f, 1f)
                },
            ) {
                Text(v.title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(v.left, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                Spacer(Modifier.height(8.dp))
                LinearWavyProgressIndicator(
                    progress = { v.progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.3f),
                )
            }
        }
    }
}

@Composable
fun LibraryBody(modifier: Modifier = Modifier, wide: Boolean = false, selectedFolder: Int = -1) {
    Column(modifier) {
        Text(
            "Continue watching",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 12.dp),
        )
        ContinueCarousel(Sample.continueWatching)
        Spacer(Modifier.height(20.dp))
        ConnectedTabs(listOf("Folders", "All videos", "Recent"), 0, Modifier.padding(horizontal = 16.dp).fillMaxWidth())
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                Sample.TOTAL,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = {}) { Ic(R.drawable.ic_sort) }
            IconButton(onClick = {}) { Ic(R.drawable.ic_grid_view) }
        }
        Spacer(Modifier.height(4.dp))
        Group(Sample.folders.size) { i, shapes ->
            val f = Sample.folders[i]
            androidx.compose.material3.SegmentedListItem(
                shapes = shapes,
                colors = if (i == selectedFolder) {
                    androidx.compose.material3.ListItemDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                } else {
                    androidx.compose.material3.ListItemDefaults.segmentedColors()
                },
                leadingContent = { FolderThumb(f.thumb) },
                supportingContent = { Text("${f.count} videos · ${f.size}") },
                trailingContent = if (f.newCount > 0) {
                    {
                        Text(
                            "${f.newCount} new",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    null
                },
            ) { Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun LibraryScreen() = Phone {
    Scaffold(
        topBar = { SearchTopBar() },
        bottomBar = { BottomNav(Tab.LIBRARY) },
        contentWindowInsets = BothInsets,
    ) { pad ->
        LibraryBody(Modifier.padding(pad).verticalScroll(rememberScrollState()))
    }
}

@Composable
fun LibraryScrolledScreen() = Phone {
    // Scrolled past the carousel: the resume button appears (MX-style, on the house list of features).
    val s = rememberScrollState(560)
    Scaffold(
        topBar = { SearchTopBar() },
        bottomBar = { BottomNav(Tab.LIBRARY) },
        floatingActionButton = { ResumeFab() },
        contentWindowInsets = BothInsets,
    ) { pad ->
        LibraryBody(Modifier.padding(pad).verticalScroll(s))
    }
}



