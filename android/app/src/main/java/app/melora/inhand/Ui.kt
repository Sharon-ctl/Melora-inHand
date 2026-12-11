package app.melora.inhand

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.SpeakerGroup
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import uniffi.melora_ffi.TrackInfo

private object MeloraMotion {
    const val FAST_MS = 120
    const val STANDARD_MS = 180
    const val PAGE_MS = 220
    const val PANEL_MS = 240
    val PRESS_SCALE = spring<Float>(
        stiffness = Spring.StiffnessMediumLow,
        dampingRatio = Spring.DampingRatioNoBouncy,
    )
}

@Composable
fun MeloraRoot(vm: PlayerViewModel) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var focusUpdateSettings by rememberSaveable { mutableStateOf(false) }
    var libraryRoute by rememberSaveable { mutableStateOf("library") }
    var selectedPlaylist by rememberSaveable { mutableStateOf("") }
    val artworkUrl = vm.current?.mediaMetadata?.artworkUri?.toString()
    val artworkAccent = rememberArtworkAccent(artworkUrl, vm.accentColor)
    val snackbar = remember { SnackbarHostState() }
    val pageStateHolder = rememberSaveableStateHolder()
    val destination = when (tab) {
        0 -> "home"
        1 -> "library|$libraryRoute|$selectedPlaylist"
        else -> "settings"
    }

    BackHandler(enabled = expanded || (tab == 1 && libraryRoute != "library")) {
        if (expanded) expanded = false else libraryRoute = "library"
    }
    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(it)
            vm.dismissMessage()
        }
    }
    LaunchedEffect(Unit) { vm.checkForUpdates() }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                Column(Modifier.navigationBarsPadding()) {
                    if (vm.current != null) MiniPlayer(vm, artworkAccent) { expanded = true }
                    MainNavigation(tab, artworkAccent) {
                        tab = it
                        if (it == 0) vm.clearSearch()
                        if (it == 1) libraryRoute = "library"
                    }
                }
            },
        ) { pad ->
            AnimatedContent(
                targetState = destination,
                modifier = Modifier.padding(pad),
                transitionSpec = {
                    (fadeIn(tween(MeloraMotion.PAGE_MS)) + slideInHorizontally(tween(MeloraMotion.PAGE_MS)) { it / 18 }) togetherWith
                        (fadeOut(tween(MeloraMotion.STANDARD_MS)) + slideOutHorizontally(tween(MeloraMotion.STANDARD_MS)) { -it / 18 })
                },
                label = "main_page_transition",
            ) { page ->
                pageStateHolder.SaveableStateProvider(page) {
                    when {
                        page == "home" -> HomeScreen(vm)
                        page == "settings" -> SettingsScreen(vm, focusUpdateSettings = focusUpdateSettings)
                        else -> {
                            val parts = page.split("|", limit = 3)
                            val route = parts.getOrElse(1) { "library" }
                            val playlist = parts.getOrElse(2) { "" }
                            LibraryScreen(
                                vm,
                                Modifier.fillMaxSize(),
                                route,
                                playlist,
                                onOpenLiked = { libraryRoute = "liked" },
                                onOpenPlaylist = { selectedPlaylist = it; libraryRoute = "playlist" },
                                onOpenLocal = { libraryRoute = "local" },
                                onAddLocalFiles = vm::addLocalFiles,
                                onBack = { libraryRoute = "library" },
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = vm.availableUpdate != null && !vm.updateBannerDismissed && !expanded,
            modifier = Modifier.align(Alignment.TopCenter).systemBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            enter = fadeIn(tween(MeloraMotion.STANDARD_MS)) + slideInVertically(tween(MeloraMotion.PAGE_MS)) { -it },
            exit = fadeOut(tween(MeloraMotion.FAST_MS)) + slideOutVertically(tween(MeloraMotion.STANDARD_MS)) { -it },
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Updates are available, click here to update",
                        modifier = Modifier.weight(1f).clickable { focusUpdateSettings = true; tab = 2 },
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    IconButton(onClick = vm::dismissUpdateBanner) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss update notice", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = expanded && vm.current != null,
            enter = fadeIn(tween(MeloraMotion.STANDARD_MS)) + slideInVertically(tween(MeloraMotion.PANEL_MS)) { it / 3 },
            exit = fadeOut(tween(MeloraMotion.FAST_MS)) + slideOutVertically(tween(MeloraMotion.STANDARD_MS)) { it / 3 },
        ) {
            NowPlaying(vm, artworkAccent) { expanded = false }
        }
    }
}

// ------------------------------------------------------- home and library

@Composable
private fun MainNavigation(selected: Int, accent: Color, onSelect: (Int) -> Unit) {
    GlassPanel(accent, Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 8.dp), corner = 32.dp) {
        val colors = NavigationBarItemDefaults.colors(
            selectedIconColor = accent,
            selectedTextColor = accent,
            indicatorColor = accent.copy(alpha = 0.17f),
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NavigationBar(
            modifier = Modifier.height(68.dp),
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets(0, 0, 0, 0),
        ) {
            NavigationBarItem(selected == 0, { onSelect(0) }, icon = { Icon(Icons.Filled.Home, "Home") }, colors = colors)
            NavigationBarItem(selected == 1, { onSelect(1) }, icon = { Icon(Icons.Filled.LibraryMusic, "Library") }, colors = colors)
            NavigationBarItem(selected == 2, { onSelect(2) }, icon = { Icon(Icons.Filled.Settings, "Settings") }, colors = colors)
        }
    }
}

@Composable
private fun HomeScreen(vm: PlayerViewModel, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    var selectedLanguage by rememberSaveable { mutableStateOf("All languages") }
    var selectedGenre by rememberSaveable { mutableStateOf("All genres") }
    var selectedArtist by rememberSaveable { mutableStateOf("All artists") }
    var categoryDialog by rememberSaveable { mutableStateOf("") }
    var showRecent by rememberSaveable { mutableStateOf(false) }
    val artistChoices = remember(vm.recommendations, vm.likedTracks) {
        (vm.likedTracks.map { it.artist } + vm.recommendations.map { it.artist } + listOf("Arijit Singh", "Taylor Swift", "The Weeknd", "Anirudh Ravichander"))
            .filter { it.isNotBlank() }.distinct().take(12)
    }
    val categoryChoices = when (categoryDialog) {
        "language" -> listOf("All languages", "English", "Hindi", "Tamil", "Telugu", "Malayalam", "Kannada", "Korean", "Spanish", "Japanese")
        "genre" -> listOf("All genres", "Pop", "Hip-hop", "Indie", "Rock", "R&B", "Classical", "Bollywood", "Lo-fi", "Electronic")
        "artist" -> listOf("All artists") + artistChoices
        else -> emptyList()
    }
    if (categoryDialog.isNotEmpty()) AlertDialog(
        onDismissRequest = { categoryDialog = "" },
        title = { Text(when (categoryDialog) { "language" -> "Choose a language"; "genre" -> "Choose a genre"; else -> "Choose an artist" }) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(categoryChoices) { choice ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                            val language = if (categoryDialog == "language") choice else selectedLanguage
                            val genre = if (categoryDialog == "genre") choice else selectedGenre
                            val artist = if (categoryDialog == "artist") choice else selectedArtist
                            selectedLanguage = language
                            selectedGenre = genre
                            selectedArtist = artist
                            categoryDialog = ""
                            val queryParts = listOf(language, genre, artist)
                                .filterNot { it.startsWith("All ") }
                            vm.searchRecommendations(if (queryParts.isEmpty()) "popular songs" else "${queryParts.joinToString(" ")} songs")
                        }.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(choice, Modifier.weight(1f))
                        val selected = when (categoryDialog) {
                            "language" -> selectedLanguage == choice
                            "genre" -> selectedGenre == choice
                            else -> selectedArtist == choice
                        }
                        if (selected) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { categoryDialog = "" }) { Text("Done") } },
    )
    if (showRecent) AlertDialog(
        onDismissRequest = { showRecent = false },
        title = { Text("Listening history") },
        text = {
            if (vm.recentTracks.isEmpty()) {
                Text("Songs you play will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(Modifier.heightIn(max = 440.dp)) {
                    items(vm.recentTracks, key = { "recent-${it.id}" }) { track ->
                        TrackRow(
                            vm, track,
                            onPlay = { vm.play(track); showRecent = false },
                            onPlayNext = { vm.playNext(track) },
                            onEnqueue = { vm.enqueue(track) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showRecent = false }) { Text("Close") } },
    )
    Box(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Melora", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White.copy(alpha = 0.07f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.13f)),
                    modifier = Modifier.clickable { showRecent = true },
                ) {
                    Text(
                        "History",
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(10.dp))
                MeloraLogo(Modifier.size(48.dp), 16.dp)
            }
            Spacer(Modifier.height(18.dp))
            GlassPanel(vm.accentColor, Modifier.fillMaxWidth(), corner = 28.dp) {
            TextField(
                value = vm.query,
                onValueChange = vm::onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                placeholder = { Text("Search songs, artists, albums") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = { if (vm.searching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.White.copy(alpha = 0.055f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.035f),
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            }
            if (vm.query.isNotBlank()) {
                Text("Search results", Modifier.padding(top = 20.dp, bottom = 6.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(vm.results, key = { it.id }) { t ->
                        TrackRow(vm, t, modifier = Modifier.animateItem(), onPlay = { focus.clearFocus(); vm.play(t) }, onPlayNext = { vm.playNext(t) }, onEnqueue = { vm.enqueue(t) })
                    }
                    if (!vm.searching && vm.results.isEmpty()) item { EmptyHint("No songs found", "Try another artist or song title") }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                    item {
                        Text("Explore", Modifier.padding(top = 18.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = selectedLanguage != "All languages", onClick = { categoryDialog = "language" }, label = { Text("Language · ${selectedLanguage.removePrefix("All languages").ifBlank { "All" }}") })
                            FilterChip(selected = selectedArtist != "All artists", onClick = { categoryDialog = "artist" }, label = { Text("Artist · ${selectedArtist.removePrefix("All artists").ifBlank { "All" }}") })
                            FilterChip(selected = selectedGenre != "All genres", onClick = { categoryDialog = "genre" }, label = { Text("Genre · ${selectedGenre.removePrefix("All genres").ifBlank { "All" }}") })
                        }
                    }
                    if (vm.similarTracks.isNotEmpty()) item {
                        Column {
                            Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("More like your favorites", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text("Picked from songs you’ve liked", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(end = 4.dp)) {
                                items(vm.similarTracks, key = { "similar-${it.id}" }) { track ->
                                    SimilarSongCard(track, Modifier.animateItem(), onClick = { vm.play(track) })
                                }
                            }
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Recommended", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("Popular songs to get you started", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { vm.refreshRecommendations() }) { Text("Refresh") }
                        }
                    }
                    if (vm.loadingRecommendations && vm.recommendations.isEmpty()) {
                        item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) } }
                    } else if (vm.recommendations.isEmpty()) {
                        item { EmptyHint("Recommendations are unavailable", "Check your connection and tap Refresh") }
                    } else {
                        items(vm.recommendations, key = { "rec-${it.id}" }) { t ->
                            TrackRow(vm, t, modifier = Modifier.animateItem(), onPlay = { vm.play(t) }, onPlayNext = { vm.playNext(t) }, onEnqueue = { vm.enqueue(t) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimilarSongCard(track: TrackInfo, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.96f else 1f,
        MeloraMotion.PRESS_SCALE,
        label = "similar_card_press",
    )
    Column(
        modifier.width(132.dp).graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(4.dp),
    ) {
        Cover(track.artUrl, Modifier.size(124.dp), 16.dp)
        Spacer(Modifier.height(7.dp))
        Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text(track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && onClick != null) 0.985f else 1f,
        MeloraMotion.PRESS_SCALE,
        label = "glass_card_press",
    )
    val cardAction = onClick
    Surface(
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .then(
                if (cardAction != null) {
                    Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = cardAction)
                } else Modifier,
            ),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.68f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
        tonalElevation = 0.dp,
    ) { content() }
}

@Composable
private fun EmptyHint(title: String, detail: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun LibraryScreen(
    vm: PlayerViewModel,
    modifier: Modifier,
    route: String,
    playlistName: String,
    onOpenLiked: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onOpenLocal: () -> Unit,
    onAddLocalFiles: (List<android.net.Uri>) -> Unit,
    onBack: () -> Unit,
) {
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var playlistToDelete by remember { mutableStateOf<String?>(null) }
    var newName by rememberSaveable { mutableStateOf("") }
    var renamePlaylist by rememberSaveable { mutableStateOf<String?>(null) }
    var renameName by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val localFilesPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        onAddLocalFiles(uris)
    }
    if (showCreate) AlertDialog(
        onDismissRequest = { showCreate = false },
        title = { Text("New playlist") },
        text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true, label = { Text("Playlist name") }) },
        confirmButton = { TextButton(enabled = newName.isNotBlank(), onClick = { vm.createPlaylist(newName); newName = ""; showCreate = false }) { Text("Create") } },
        dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
    )
    playlistToDelete?.let { name -> AlertDialog(
        onDismissRequest = { playlistToDelete = null },
        title = { Text("Delete playlist?") },
        text = { Text("“$name” and its saved list will be removed.") },
        confirmButton = { TextButton(onClick = { vm.deletePlaylist(name); playlistToDelete = null }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { playlistToDelete = null }) { Text("Cancel") } },
    ) }
    renamePlaylist?.let { oldName -> AlertDialog(
        onDismissRequest = { renamePlaylist = null },
        title = { Text("Rename playlist") },
        text = { OutlinedTextField(value = renameName, onValueChange = { renameName = it }, singleLine = true, label = { Text("Playlist name") }) },
        confirmButton = { TextButton(enabled = renameName.isNotBlank(), onClick = { vm.renamePlaylist(oldName, renameName); renamePlaylist = null }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { renamePlaylist = null }) { Text("Cancel") } },
    ) }
    val detail = route != "library"
    val tracks = when (route) { "liked" -> vm.likedTracks; "playlist" -> vm.playlists[playlistName].orEmpty(); "local" -> vm.localTracks; else -> emptyList() }
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            if (detail) IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
            Column(Modifier.weight(1f)) {
                Text(if (!detail) "Your library" else when (route) { "liked" -> "Liked songs"; "local" -> "On this device"; else -> playlistName }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(if (!detail) "Your music, kept close" else "${tracks.size} songs", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!detail) IconButton(onClick = { showCreate = true }) { Icon(Icons.Filled.Add, contentDescription = "Create playlist", tint = MaterialTheme.colorScheme.primary) }
            if (route == "local") IconButton(onClick = { localFilesPicker.launch(arrayOf("audio/*")) }) { Icon(Icons.Filled.Add, contentDescription = "Add audio files", tint = MaterialTheme.colorScheme.primary) }
        }
        if (!detail) {
            LazyColumn(contentPadding = PaddingValues(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    GlassCard(Modifier.fillMaxWidth(), onClick = onOpenLiked) {
                        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(58.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Favorite, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                            }
                            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Text("Liked songs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${vm.likedTracks.size} songs", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Filled.PlaylistAdd, contentDescription = "Open liked songs", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    GlassCard(Modifier.fillMaxWidth(), onClick = onOpenLocal) {
                        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AudioFile, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Text("On this device", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${vm.localTracks.size} audio files", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Filled.PlaylistAdd, contentDescription = "Open local audio", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Playlists", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { showCreate = true }) { Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp)); Text("Create") }
                    }
                }
                if (vm.playlists.isEmpty()) item { EmptyHint("No playlists yet", "Create one, then add songs from any track menu") }
                items(vm.playlists.keys.toList(), key = { it }) { name ->
                    var menu by remember { mutableStateOf(false) }
                    GlassCard(Modifier.fillMaxWidth().animateItem(), onClick = { onOpenPlaylist(name) }) {
                        Row(Modifier.padding(start = 15.dp, end = 8.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = .07f)), contentAlignment = Alignment.Center) { Icon(Icons.Filled.MusicNote, null, tint = MaterialTheme.colorScheme.primary) }
                            Column(Modifier.weight(1f).padding(start = 13.dp)) {
                                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                Text("${vm.playlists[name].orEmpty().size} songs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Playlist options") }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text("Open") }, onClick = { menu = false; onOpenPlaylist(name) })
                                    DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; renameName = name; renamePlaylist = name })
                                    DropdownMenuItem(text = { Text("Delete playlist") }, onClick = { menu = false; playlistToDelete = name })
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (tracks.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { vm.playCollection(tracks) }) {
                    Icon(painterResource(R.drawable.ic_melora_play_arrow), contentDescription = null, modifier = Modifier.size(18.dp)); Text("  Play all")
                }
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
                if (tracks.isEmpty()) item {
                    EmptyHint(
                        when (route) { "liked" -> "Songs you like will show up here"; "local" -> "No local audio yet"; else -> "This playlist is empty" },
                        when (route) { "liked" -> "Tap the heart on a song to save it"; "local" -> "Tap + to add audio files from your device"; else -> "Add tracks from the Home tab" },
                    )
                }
                items(tracks, key = { it.id }) { track ->
                    TrackRow(
                        vm,
                        track,
                        modifier = Modifier.animateItem(),
                        onPlay = { vm.playCollection(tracks, tracks.indexOf(track)) },
                        onPlayNext = { vm.playNext(track) },
                        onEnqueue = { vm.enqueue(track) },
                        onRemove = when (route) {
                            "playlist" -> ({ vm.removeFromPlaylist(playlistName, track) })
                            "local" -> ({ vm.removeLocalTrack(track) })
                            else -> null
                        },
                        onMoveUp = if (route == "playlist" && tracks.indexOf(track) > 0) ({ vm.movePlaylistTrack(playlistName, tracks.indexOf(track), tracks.indexOf(track) - 1) }) else null,
                        onMoveDown = if (route == "playlist" && tracks.indexOf(track) < tracks.lastIndex) ({ vm.movePlaylistTrack(playlistName, tracks.indexOf(track), tracks.indexOf(track) + 1) }) else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(vm: PlayerViewModel, modifier: Modifier = Modifier, focusUpdateSettings: Boolean = false) {
    val context = LocalContext.current
    val settingsListState = rememberLazyListState()
    LaunchedEffect(focusUpdateSettings) {
        if (focusUpdateSettings) settingsListState.animateScrollToItem(5)
    }
    var pendingLibraryImport by remember { mutableStateOf<android.net.Uri?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(vm::exportLibrary)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingLibraryImport = uri
    }
    pendingLibraryImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingLibraryImport = null },
            title = { Text("Replace this library?") },
            text = { Text("Importing replaces your current liked songs, playlists, and listening history.") },
            confirmButton = { TextButton(onClick = { vm.importLibrary(uri); pendingLibraryImport = null }) { Text("Import") } },
            dismissButton = { TextButton(onClick = { pendingLibraryImport = null }) { Text("Cancel") } },
        )
    }
    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 20.dp),
        state = settingsListState,
        contentPadding = PaddingValues(top = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(Modifier.padding(bottom = 2.dp)) {
                Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Make Melora feel like yours", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Playback speed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Adjust the playback rate. Changes apply immediately.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                            FilterChip(
                                selected = vm.playbackSpeed == speed,
                                onClick = { vm.applyPlaybackSpeed(speed) },
                                label = { Text(if (speed == 1f) "Normal" else "${speed}×") },
                            )
                        }
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Library backup file", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Export or restore liked songs, playlists, and listening history. Local file links only work on this device.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    vm.libraryStorageError?.let { Text(it, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { exportLauncher.launch("Melora-library.json") }) { Text("Export") }
                        TextButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) }) { Text("Import") }
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Playback diagnostics", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (vm.playbackDiagnostics.isNotEmpty()) TextButton(onClick = vm::clearPlaybackDiagnostics) { Text("Clear") }
                    }
                    Text("Saved on this device only", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (vm.playbackDiagnostics.isEmpty()) {
                        Text("No playback errors recorded", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
                    } else {
                        vm.playbackDiagnostics.take(5).forEach { diagnostic ->
                            Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                                Text("${diagnostic.title} · ${diagnostic.code}", style = MaterialTheme.typography.labelLarge)
                                Text(diagnostic.detail.take(180), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Palette, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text("Accent color", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(MeloraAccentOptions[vm.accentColorIndex].name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MeloraAccentOptions.forEachIndexed { index, option ->
                            val selected = vm.accentColorIndex == index
                            Column(
                                Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { vm.selectAccentColor(index) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(option.color)
                                        .then(if (selected) Modifier.border(2.dp, Color.White, CircleShape) else Modifier),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(option.name, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.SystemUpdate, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("App updates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Current version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (vm.checkingUpdates) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(vm.updateMessage, style = MaterialTheme.typography.bodyMedium)
                    if (vm.downloadingUpdate) {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { vm.updateDownloadProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TextButton(onClick = vm::cancelUpdateDownload, modifier = Modifier.align(Alignment.End)) { Text("Cancel download") }
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = vm::checkForUpdates,
                                enabled = !vm.checkingUpdates,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            ) { Text(if (vm.checkingUpdates) "Checking…" else "Check for updates") }
                            vm.availableUpdate?.let { update ->
                                Button(
                                    onClick = vm::downloadAndInstallUpdate,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                ) { Text("Install ${update.versionName}") }
                            }
                        }
                    }
                    vm.availableUpdate?.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                        Spacer(Modifier.height(12.dp))
                        Text("Release notes", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(notes.take(500), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Release updates work with apps signed by Melora’s stable release key. A one-time reinstall may be needed for older builds.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    MeloraLogo(Modifier.size(42.dp), 14.dp)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text("Melora inHand", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Music, simply yours.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Library backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Melora saves liked songs, playlists, and listening history in Android backup. Restore depends on Android backup being enabled and available for your device. Export a library file for a copy you control before uninstalling.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Installing safely", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Download Melora only from its official GitHub releases. Each release includes a SHA-256 checksum and APK signing certificate details. Play Protect can still ask to scan apps installed outside Google Play; keep it enabled and scan the APK if prompted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/Sharon-ctl/Melora-inHand/releases/latest")))
                    }) { Text("Open official releases") }
                }
            }
        }
    }
}

@Composable
private fun MeloraLogo(modifier: Modifier = Modifier, cornerRadius: Dp = 14.dp) {
    Box(
        modifier.clip(RoundedCornerShape(cornerRadius)).background(
            Brush.linearGradient(listOf(Color(0xFFF44577), Color(0xFF9C3EC5))),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = "Melora logo",
            tint = Color.White,
            modifier = Modifier.fillMaxSize().padding(cornerRadius * 0.28f),
        )
    }
}

@Composable
private fun TrackRow(
    vm: PlayerViewModel,
    t: TrackInfo,
    modifier: Modifier = Modifier,
    onPlay: () -> Unit,
    onPlayNext: () -> Unit,
    onEnqueue: () -> Unit,
    onRemove: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    var menu by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.985f else 1f,
        MeloraMotion.PRESS_SCALE,
        label = "track_row_press",
    )
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.38f))
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f), RoundedCornerShape(18.dp))
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onPlay)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(t.artUrl, Modifier.size(52.dp), 8.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                t.artist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        t.durationSecs?.let {
            Text(
                formatClock(it.toLong() * 1000L),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = { vm.toggleLiked(t) }) {
            AnimatedHeart(vm.isLiked(t.id), Modifier.size(20.dp))
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "More")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Play next") },
                    onClick = {
                        menu = false
                        onPlayNext()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Add to queue") },
                    onClick = {
                        menu = false
                        onEnqueue()
                    },
                )
                DropdownMenuItem(
                    text = { Text(if (vm.isLiked(t.id)) "Remove from liked songs" else "Add to liked songs") },
                    onClick = { menu = false; vm.toggleLiked(t) },
                )
                if (vm.playlists.isEmpty()) {
                    DropdownMenuItem(text = { Text("Create a playlist in Library") }, onClick = { menu = false; vm.showLibraryMessage() })
                } else {
                    vm.playlists.keys.forEach { name ->
                        DropdownMenuItem(text = { Text("Add to $name") }, onClick = { menu = false; vm.addToPlaylist(name, t) })
                    }
                }
                if (onRemove != null) DropdownMenuItem(text = { Text("Remove from playlist") }, onClick = { menu = false; onRemove() })
                if (onMoveUp != null) DropdownMenuItem(text = { Text("Move up") }, onClick = { menu = false; onMoveUp() })
                if (onMoveDown != null) DropdownMenuItem(text = { Text("Move down") }, onClick = { menu = false; onMoveDown() })
            }
        }
    }
}

@Composable
private fun AnimatedHeart(liked: Boolean, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = liked,
        transitionSpec = {
            (scaleIn(tween(MeloraMotion.STANDARD_MS)) + fadeIn(tween(MeloraMotion.FAST_MS))) togetherWith
                (scaleOut(tween(MeloraMotion.FAST_MS)) + fadeOut(tween(MeloraMotion.FAST_MS)))
        },
        label = "like_toggle",
    ) { selected ->
        Icon(
            if (selected) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = if (selected) "Unlike song" else "Like song",
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
    }
}

@Composable
private fun Cover(model: Any?, modifier: Modifier, corner: Dp) {
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

// ------------------------------------------------------------ mini player

@Composable
private fun MiniPlayer(vm: PlayerViewModel, accent: Color, onOpen: () -> Unit) {
    val item = vm.current ?: return
    val md = item.mediaMetadata
    val currentTrack = remember(item) {
        TrackInfo(
            id = item.mediaId,
            title = md.title?.toString().orEmpty(),
            artist = md.artist?.toString().orEmpty(),
            durationSecs = md.durationMs?.div(1000L)?.toUInt(),
            artUrl = md.artworkUri?.toString().orEmpty(),
        )
    }
    val openInteraction = remember { MutableInteractionSource() }
    val openPressed by openInteraction.collectIsPressedAsState()
    val openScale by animateFloatAsState(
        if (openPressed) 0.985f else 1f,
        MeloraMotion.PRESS_SCALE,
        label = "mini_player_press",
    )
    GlassPanel(
        accent,
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        artworkUrl = md.artworkUri?.toString(),
    ) {
        Column {
            LinearProgressIndicator(
                progress = {
                    val duration = vm.durationMs
                    if (duration > 0L) (vm.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
                },
                modifier = Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)),
                color = accent,
                trackColor = Color.Transparent,
            )
            Row(
                Modifier
                    .graphicsLayer { scaleX = openScale; scaleY = openScale }
                    .clickable(interactionSource = openInteraction, indication = null, onClick = onOpen)
                    .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(md.artworkUri, Modifier.size(46.dp), 12.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        md.title?.toString().orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        md.artist?.toString().orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { vm.toggleLiked(currentTrack) }) {
                    AnimatedHeart(vm.isLiked(item.mediaId))
                }
                IconButton(onClick = vm::togglePlay) {
                    Icon(
                        painterResource(if (vm.playing) R.drawable.ic_melora_pause else R.drawable.ic_melora_play_arrow),
                        contentDescription = if (vm.playing) "Pause" else "Play",
                    )
                }
                IconButton(onClick = vm::next) {
                    Icon(painterResource(R.drawable.ic_melora_skip_next), contentDescription = "Next")
                }
            }
        }
    }
}

// ------------------------------------------------------------ now playing

private enum class PlayerPanel { Cover, Lyrics, Queue, Visualizer }

@Composable
private fun NowPlaying(vm: PlayerViewModel, accent: Color, onClose: () -> Unit) {
    val item = vm.current ?: return
    val md = item.mediaMetadata
    val currentTrack = remember(item) {
        TrackInfo(
            id = item.mediaId,
            title = md.title?.toString().orEmpty(),
            artist = md.artist?.toString().orEmpty(),
            durationSecs = md.durationMs?.div(1000L)?.toUInt(),
            artUrl = md.artworkUri?.toString().orEmpty(),
        )
    }
    var panel by rememberSaveable { mutableStateOf(PlayerPanel.Cover) }
    var showAudioOutputs by rememberSaveable { mutableStateOf(false) }
    var showSleepTimer by rememberSaveable { mutableStateOf(false) }
    BackHandler(panel != PlayerPanel.Cover) { panel = PlayerPanel.Cover }
    LaunchedEffect(item.mediaId, panel) {
        if (panel == PlayerPanel.Lyrics) vm.loadLyrics(currentTrack)
    }

    if (showAudioOutputs) AlertDialog(
        onDismissRequest = { showAudioOutputs = false },
        title = { Text("Available audio devices (${vm.audioOutputs.size})") },
        text = {
            if (vm.audioOutputs.isEmpty()) Text("No audio output devices are available.")
            else Column {
                Text("Choose where Melora should play.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                vm.audioOutputs.forEach { device ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { vm.selectAudioOutput(device.id) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = vm.selectedAudioOutputId == device.id,
                            onClick = { vm.selectAudioOutput(device.id) },
                        )
                        Text(device.name, Modifier.padding(start = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { showAudioOutputs = false }) { Text("Close") }
                TextButton(
                    onClick = { vm.applySelectedAudioOutput(); showAudioOutputs = false },
                    enabled = vm.selectedAudioOutputId != null,
                ) { Text("Change output") }
            }
        },
    )
    if (showSleepTimer) AlertDialog(
        onDismissRequest = { showSleepTimer = false },
        title = { Text("Sleep timer") },
        text = {
            Column {
                Text("Pause playback after a set time.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (vm.sleepTimerRemainingMs > 0L) {
                    Spacer(Modifier.height(8.dp))
                    Text("Remaining ${formatClock(vm.sleepTimerRemainingMs)}", fontWeight = FontWeight.SemiBold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf(15, 30, 45, 60).forEach { minutes ->
                        TextButton(onClick = { vm.setSleepTimer(minutes); showSleepTimer = false }) { Text("${minutes}m") }
                    }
                }
            }
        },
        confirmButton = {
            if (vm.sleepTimerRemainingMs > 0L) TextButton(onClick = { vm.setSleepTimer(0); showSleepTimer = false }) { Text("Cancel timer") }
            else TextButton(onClick = { showSleepTimer = false }) { Text("Close") }
        },
    )

    val colorScheme = MaterialTheme.colorScheme.copy(
        primary = accent,
        onPrimary = inkOnAccent(accent),
        onSurface = Color(0xFFFCF8FC),
        onSurfaceVariant = Color(0xFFDED8E2),
    )
    MaterialTheme(colorScheme = colorScheme) {
        Box(Modifier.fillMaxSize()) {
            ArtworkAtmosphere(currentTrack.artUrl, accent, Modifier.fillMaxSize())
            BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 18.dp)) {
                val wide = maxWidth >= 560.dp && maxWidth > maxHeight
                val activePanel: @Composable (Modifier) -> Unit = { modifier ->
                    AnimatedContent(
                        targetState = panel,
                        modifier = modifier,
                        contentAlignment = Alignment.Center,
                        transitionSpec = {
                            (fadeIn(tween(MeloraMotion.PANEL_MS)) + scaleIn(tween(MeloraMotion.PANEL_MS), initialScale = 0.96f)) togetherWith
                                (fadeOut(tween(MeloraMotion.FAST_MS)) + scaleOut(tween(MeloraMotion.STANDARD_MS), targetScale = 0.98f))
                        },
                        label = "now playing panel",
                    ) { visible ->
                        when (visible) {
                            PlayerPanel.Queue -> QueueList(vm)
                            PlayerPanel.Lyrics -> LyricsPanel(vm, currentTrack.id)
                            PlayerPanel.Visualizer -> VisualizerPanel(vm.playing, accent)
                            PlayerPanel.Cover -> PlayerArtwork(currentTrack.artUrl)
                        }
                    }
                }
                val controls: @Composable (Modifier) -> Unit = { modifier ->
                    PlayerControls(vm, currentTrack, modifier) {
                        vm.openAudioOutputPicker()
                        showAudioOutputs = true
                    }
                }
                Column(Modifier.fillMaxSize()) {
                    GlassPanel(accent, Modifier.fillMaxWidth().padding(vertical = 8.dp), corner = 28.dp, artworkUrl = currentTrack.artUrl) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = onClose) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Close player")
                            }
                            Spacer(Modifier.weight(1f))
                            val toggle: (PlayerPanel) -> Unit = { panel = if (panel == it) PlayerPanel.Cover else it }
                            PlayerPanelButton(Icons.Filled.ClosedCaption, "Lyrics", panel == PlayerPanel.Lyrics) { toggle(PlayerPanel.Lyrics) }
                            PlayerPanelButton(Icons.Filled.GraphicEq, "Visualizer", panel == PlayerPanel.Visualizer) { toggle(PlayerPanel.Visualizer) }
                            PlayerPanelButton(Icons.AutoMirrored.Filled.QueueMusic, "Queue", panel == PlayerPanel.Queue) { toggle(PlayerPanel.Queue) }
                            PlayerPanelButton(Icons.Filled.Alarm, "Sleep timer", vm.sleepTimerRemainingMs > 0L) { showSleepTimer = true }
                        }
                    }
                    if (wide) {
                        Row(
                            Modifier.weight(1f).fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            activePanel(Modifier.weight(1f).fillMaxHeight())
                            controls(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()))
                        }
                    } else {
                        activePanel(Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp))
                        controls(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerPanelButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    IconButton(onClick = onClick, modifier = Modifier.semantics { selected = active }) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(if (active) accent.copy(alpha = 0.18f) else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = if (active) accent else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun PlayerArtwork(artworkUrl: String) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        val shape = RoundedCornerShape(30.dp)
        val artModifier = Modifier.size(side).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
        Box(artModifier, contentAlignment = Alignment.Center) {
            Icon(
                Icons.Filled.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(68.dp),
            )
            if (artworkUrl.isNotBlank()) {
                AsyncImage(artworkUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun PlayerControls(vm: PlayerViewModel, track: TrackInfo, modifier: Modifier, openOutputs: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dim = scheme.onSurfaceVariant
    val playRadius by animateDpAsState(if (vm.playing) 19.dp else 28.dp, tween(220), label = "play button shape")
    val canGoPrevious by remember(vm) { derivedStateOf { vm.canGoPrevious } }
    GlassPanel(scheme.primary, modifier, corner = 30.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = dim,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { vm.toggleLiked(track) }) { AnimatedHeart(vm.isLiked(track.id)) }
            }
            PlaybackProgress(vm, dim)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = vm::toggleShuffle) {
                    Icon(painterResource(R.drawable.ic_melora_shuffle), "Shuffle", tint = if (vm.shuffle) scheme.primary else dim)
                }
                IconButton(onClick = vm::previous, enabled = canGoPrevious) {
                    Icon(painterResource(R.drawable.ic_melora_skip_previous), "Previous", Modifier.size(30.dp),
                        tint = if (canGoPrevious) scheme.onSurface else dim.copy(alpha = 0.38f))
                }
                FilledIconButton(
                    onClick = vm::togglePlay,
                    modifier = Modifier.size(width = 64.dp, height = 56.dp),
                    shape = RoundedCornerShape(playRadius),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                ) {
                    if (vm.buffering) CircularProgressIndicator(Modifier.size(24.dp), color = scheme.onPrimary, strokeWidth = 3.dp)
                    else Icon(
                        painterResource(if (vm.playing) R.drawable.ic_melora_pause else R.drawable.ic_melora_play_arrow),
                        if (vm.playing) "Pause" else "Play",
                        Modifier.size(34.dp),
                    )
                }
                IconButton(onClick = vm::next) {
                    Icon(painterResource(R.drawable.ic_melora_skip_next), "Next", Modifier.size(30.dp))
                }
                IconButton(onClick = vm::cycleRepeat) {
                    Icon(
                        if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        "Repeat",
                        tint = if (vm.repeatMode != Player.REPEAT_MODE_OFF) scheme.primary else dim,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    vm.updatePlayerVolume(if (vm.volume > 0f) 0f else 0.8f)
                    vm.persistVolume()
                }) {
                    Icon(
                        when {
                            vm.volume <= 0f -> Icons.AutoMirrored.Filled.VolumeOff
                            vm.volume < 0.67f -> Icons.AutoMirrored.Filled.VolumeDown
                            else -> Icons.AutoMirrored.Filled.VolumeUp
                        },
                        if (vm.volume <= 0f) "Unmute" else "Mute",
                        tint = dim,
                    )
                }
                MeloraSlider(vm.volume, vm::updatePlayerVolume, vm::persistVolume, Modifier.weight(1f), scheme.primary, 10.dp)
                IconButton(onClick = openOutputs) { Icon(Icons.Filled.SpeakerGroup, "Audio output", tint = dim) }
            }
        }
    }
}

@Composable
private fun LyricsPanel(vm: PlayerViewModel, trackId: String) {
    val trackLyrics = vm.lyrics?.takeIf { it.trackId == trackId }
    val lines = trackLyrics?.lines.orEmpty()
    val listState = rememberLazyListState()
    val dragging by listState.interactionSource.collectIsDraggedAsState()
    val activeIndex by remember(trackLyrics) {
        derivedStateOf {
            if (trackLyrics?.isSynced != true) -1
            else lines.indexOfLast { it.positionMs != null && it.positionMs <= vm.positionMs }
        }
    }
    val scrollOffset = with(LocalDensity.current) { 58.dp.roundToPx() }
    LaunchedEffect(trackId, activeIndex) {
        if (activeIndex >= 0 && !dragging) listState.animateScrollToItem(activeIndex, scrollOffset = -scrollOffset)
    }
    GlassPanel(MaterialTheme.colorScheme.primary, Modifier.fillMaxSize(), corner = 30.dp) {
        when {
            vm.lyricsLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            lines.isEmpty() -> Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                val message = if (trackLyrics?.isInstrumental == true) "Instrumental track"
                else vm.lyricsMessage.ifBlank { "Lyrics aren’t available for this song." }
                Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 58.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                itemsIndexed(lines, key = { index, _ -> "$trackId-lyric-$index" }) { index, line ->
                    LyricLineText(
                        line = line,
                        active = index == activeIndex,
                        passed = index < activeIndex,
                        synced = trackLyrics?.isSynced == true,
                        position = { vm.positionMs },
                        nextStart = lines.getOrNull(index + 1)?.positionMs,
                        onClick = line.positionMs?.let { start -> ({ vm.seekTo(start) }) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricLineText(
    line: LyricLine,
    active: Boolean,
    passed: Boolean,
    synced: Boolean,
    position: () -> Long,
    nextStart: Long?,
    onClick: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val color by androidx.compose.animation.animateColorAsState(
        targetValue = when {
            active || !synced -> colors.onSurface
            passed -> colors.onSurfaceVariant.copy(alpha = 0.62f)
            else -> colors.onSurfaceVariant.copy(alpha = 0.80f)
        },
        animationSpec = tween(260),
        label = "lyric emphasis",
    )
    val scale by animateFloatAsState(if (active) 1f else 0.94f, MeloraMotion.PRESS_SCALE, label = "lyric scale")
    val activeWord by remember(line, active) {
        derivedStateOf { if (active) line.words.indexOfLast { it.positionMs <= position() } else -1 }
    }
    val text = remember(line, active, activeWord, colors.primary, colors.onSurfaceVariant) {
        buildAnnotatedString {
            append(line.text)
            if (active && line.words.isNotEmpty()) {
                line.words.forEachIndexed { index, word ->
                    val wordColor = when {
                        index == activeWord -> colors.primary
                        index < activeWord -> colors.onSurface
                        else -> colors.onSurfaceVariant.copy(alpha = 0.78f)
                    }
                    addStyle(SpanStyle(color = wordColor), word.start, word.end)
                }
            }
        }
    }
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val indicator by animateFloatAsState(if (active) 1f else 0f, tween(220), label = "active lyric marker")
        Canvas(Modifier.width(3.dp).height(23.dp).clip(CircleShape)) {
            val start = line.positionMs
            val end = nextStart
            drawRect(colors.primary.copy(alpha = 0.24f * indicator))
            if (active && start != null && end != null && end > start) {
                val progress = ((position() - start).toFloat() / (end - start)).coerceIn(0f, 1f)
                drawRect(colors.primary.copy(alpha = indicator), size = size.copy(height = size.height * progress))
            } else {
                drawRect(colors.primary.copy(alpha = indicator))
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0.5f)
            },
            color = color,
            style = if (synced) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
            fontWeight = if (synced) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun PlaybackProgress(vm: PlayerViewModel, dim: Color) {
    var scrub by remember { mutableStateOf<Float?>(null) }
    val duration = vm.durationMs
    val position = vm.positionMs
    val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val shownPosition = scrub?.let { (it * duration).toLong() } ?: position
    val primary = MaterialTheme.colorScheme.primary

    MeloraSlider(
        value = scrub ?: fraction,
        onValueChange = { scrub = it },
        onValueChangeFinished = {
            val target = scrub
            if (target != null && duration > 0) vm.seekTo((target * duration).toLong())
            scrub = null
        },
        accent = primary,
        thumbDiameter = 13.dp,
        outlinedThumb = true,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatClock(shownPosition), style = MaterialTheme.typography.labelMedium, color = dim)
        Text(formatClock(duration), style = MaterialTheme.typography.labelMedium, color = dim)
    }
}

@Composable
private fun MeloraSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color,
    thumbDiameter: Dp,
    outlinedThumb: Boolean = false,
) {
    val currentValue by rememberUpdatedState(value.coerceIn(0f, 1f))
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val density = LocalDensity.current
    val insetPx = with(density) { (thumbDiameter / 2f + 1.dp).toPx() }
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
    val thumbStroke = with(density) { 1.5.dp.toPx() }

    val touchModifier = Modifier.pointerInput(insetPx) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val range = (size.width - insetPx * 2f).coerceAtLeast(1f)
            fun updateFromX(x: Float) {
                currentOnValueChange(((x - insetPx) / range).coerceIn(0f, 1f))
            }
            updateFromX(down.position.x)
            val drag = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                change.consume()
                updateFromX(change.position.x)
            }
            if (drag != null) {
                horizontalDrag(down.id) { change ->
                    updateFromX(change.position.x)
                    change.consume()
                }
            }
            currentOnFinished()
        }
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .then(touchModifier)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(currentValue, 0f..1f)
                setProgress { target ->
                    currentOnValueChange(target.coerceIn(0f, 1f))
                    currentOnFinished()
                    true
                }
            },
    ) {
        val centerY = size.height / 2f
        val startX = insetPx
        val endX = (size.width - insetPx).coerceAtLeast(startX + 1f)
        val thumbX = startX + (endX - startX) * currentValue
        drawLine(trackColor, Offset(startX, centerY), Offset(endX, centerY), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        drawLine(accent, Offset(startX, centerY), Offset(thumbX, centerY), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        val radius = thumbDiameter.toPx() / 2f
        if (outlinedThumb) drawCircle(Color.White.copy(alpha = 0.92f), radius = radius + thumbStroke, center = Offset(thumbX, centerY))
        drawCircle(accent, radius = radius, center = Offset(thumbX, centerY))
    }
}

@Composable
private fun QueueList(vm: PlayerViewModel) {
    val state = rememberLazyListState()
    val edgeSize = with(LocalDensity.current) { 48.dp.toPx() }
    val scrollStep = with(LocalDensity.current) { 28.dp.toPx() }
    var draggedIndex by remember { mutableIntStateOf(-1) }
    var draggedOffset by remember { mutableFloatStateOf(0f) }
    var autoScrollDirection by remember { mutableIntStateOf(0) }
    LaunchedEffect(vm.queueIndex) {
        if (draggedIndex < 0 && vm.queue.isNotEmpty()) state.animateScrollToItem(vm.queueIndex.coerceIn(0, vm.queue.lastIndex))
    }
    LaunchedEffect(autoScrollDirection, draggedIndex) {
        while (autoScrollDirection != 0 && draggedIndex >= 0) {
            state.scrollBy(scrollStep * autoScrollDirection)
            delay(16)
        }
    }
    Column(Modifier.fillMaxSize()) {
        Text(
            "Press and hold a song to drag it",
            Modifier.padding(start = 4.dp, top = 4.dp, bottom = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyColumn(Modifier.fillMaxSize(), state = state) {
            itemsIndexed(vm.queue, key = { i, item ->
                val occurrence = vm.queue.take(i + 1).count { it.mediaId == item.mediaId }
                "${item.mediaId}#$occurrence"
            }) { i, item ->
            val md = item.mediaMetadata
            val active = i == vm.queueIndex
            val dragKey = "${item.mediaId}#${vm.queue.take(i + 1).count { it.mediaId == item.mediaId }}"
            val currentItemIndex by rememberUpdatedState(i)
            Row(
                Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .graphicsLayer { translationY = if (draggedIndex == i) draggedOffset else 0f }
                    .pointerInput(dragKey) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggedIndex = currentItemIndex
                                draggedOffset = 0f
                            },
                            onDragEnd = {
                                draggedIndex = -1
                                draggedOffset = 0f
                                autoScrollDirection = 0
                            },
                            onDragCancel = {
                                draggedIndex = -1
                                draggedOffset = 0f
                                autoScrollDirection = 0
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (draggedIndex < 0) return@detectDragGesturesAfterLongPress
                                draggedOffset += dragAmount.y
                                val dragged = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == draggedIndex }
                                    ?: return@detectDragGesturesAfterLongPress
                                val center = dragged.offset + dragged.size / 2f + draggedOffset
                                val layout = state.layoutInfo
                                val target = layout.visibleItemsInfo.firstOrNull {
                                    it.index != draggedIndex && center >= it.offset + it.size / 2f && center <= it.offset + it.size
                                } ?: layout.visibleItemsInfo.firstOrNull {
                                    it.index != draggedIndex && center <= it.offset + it.size / 2f && center >= it.offset
                                }
                                if (target != null) {
                                    vm.moveQueueItem(draggedIndex, target.index)
                                    draggedIndex = target.index
                                    draggedOffset = 0f
                                }
                                autoScrollDirection = when {
                                    center > layout.viewportEndOffset - edgeSize -> 1
                                    center < layout.viewportStartOffset + edgeSize -> -1
                                    else -> 0
                                }
                            },
                        )
                    }
                    .clickable { vm.skipTo(i) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(md.artworkUri, Modifier.size(44.dp), 8.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        md.title?.toString().orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        md.artist?.toString().orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { vm.removeFromQueue(i) }) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove from queue")
                }
            }
        }
        }
    }
}

private fun formatClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total / 60) % 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
