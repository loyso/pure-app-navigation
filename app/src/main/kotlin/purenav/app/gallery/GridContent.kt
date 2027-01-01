package purenav.app.gallery

import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.material3.buttons.MuteButton
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import kotlinx.coroutines.flow.filter
import purenav.app.R
import purenav.app.insets.LocalSafeArea
import purenav.app.permission.AccessNeeded
import purenav.app.playback.Showing
import purenav.app.transition.FlightLayer
import purenav.app.transition.LocalSharedTransitionScope
import purenav.app.transition.abovePhotos
import purenav.app.transition.flightBounds
import purenav.app.transition.gridPhotoRequest
import purenav.app.transition.sharedMedia
import purenav.app.ui.Action
import purenav.app.ui.GalleryFailed
import purenav.app.ui.Message
import purenav.app.ui.Spacing
import purenav.core.data.Access
import purenav.core.model.Language
import purenav.core.model.MediaData
import purenav.core.model.MediaId
import purenav.core.model.ThemeChoice
import purenav.core.model.ThumbnailSize

@Composable
fun GridContent(
    state: GridUiState,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onTryAgain: () -> Unit,
    onOpenViewer: (MediaId) -> Unit,
    gridState: LazyGridState = rememberLazyGridState(),
    onChooseSize: (ThumbnailSize) -> Unit = {},
    onChooseTheme: (ThemeChoice) -> Unit = {},
    onChooseAutoplay: (Boolean) -> Unit = {},
    onChooseLanguage: (Language) -> Unit = {},
    onOpenAbout: () -> Unit = {},
    showing: Showing? = null,
    onFlying: (Boolean) -> Unit = {},
    onSwitchSound: () -> Unit = {},
) {
    if (state.access == Access.NeedsPermission) {
        AccessNeeded(stringResource(R.string.access_for_photos), state.dialog, onRequestAccess, onOpenSettings)
        return
    }
    when (val photos = state.photos) {
        GridPhotos.Starting -> Unit
        GridPhotos.Loading -> Message(stringResource(R.string.loading_photos))
        is GridPhotos.Failed -> GalleryFailed(photos.failure, onTryAgain)
        is GridPhotos.Ready -> Column(Modifier.fillMaxSize()) {
            val picked = state.access == Access.Partial
            if (picked) PickedHeader(onRequestAccess)
            when {
                photos.items.isEmpty() -> Message(stringResource(R.string.no_photos))
                else -> Box(Modifier.fillMaxSize()) {
                    val barsOver = if (picked) LocalSafeArea.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom) else LocalSafeArea.current
                    var menuHeight by rememberSaveable { mutableIntStateOf(0) }
                    Photos(photos.items, state.size, barsOver, menuHeight, gridState, showing, onFlying, onSwitchSound, onChooseSize, onOpenViewer)
                    if (!picked) StatusBarShade()
                    GridMenu(
                        size = state.size,
                        onChooseSize = onChooseSize,
                        theme = state.theme,
                        onChooseTheme = onChooseTheme,
                        autoplay = state.autoplay,
                        onChooseAutoplay = onChooseAutoplay,
                        onChooseLanguage = onChooseLanguage,
                        onOpenAbout = onOpenAbout,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .windowInsetsPadding(barsOver)
                            .onSizeChanged { menuHeight = it.height }
                            .abovePhotos()
                            .padding(Spacing.screenMargin),
                    )
                }
            }
        }
    }
}

@Composable
private fun PickedHeader(onPickMore: () -> Unit) {
    ListItem(
        modifier = Modifier.windowInsetsPadding(LocalSafeArea.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
        trailingContent = { Action(stringResource(R.string.pick_more), onPickMore) },
    ) {
        Text(stringResource(R.string.showing_picked))
    }
}

@Composable
private fun Photos(items: List<MediaData>, size: ThumbnailSize, barsOver: WindowInsets, menuHeight: Int, gridState: LazyGridState, showing: Showing?, onFlying: (Boolean) -> Unit, onSwitchSound: () -> Unit, onChooseSize: (ThumbnailSize) -> Unit, onOpenViewer: (MediaId) -> Unit) {
    val cells = GridCells.Adaptive(size.smallestCell)
    val padding = barsOver.add(WindowInsets(Spacing.aroundPhoto, Spacing.aroundPhoto, Spacing.aroundPhoto, Spacing.aroundPhoto)).asPaddingValues()
    val direction = LocalLayoutDirection.current
    val flight = remember(gridState, direction) { GridFlight(gridState, size, direction) }
    val gap = with(LocalDensity.current) { Spacing.aroundPhoto.toPx() }
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    val latestOnFlying by rememberUpdatedState(onFlying)
    LaunchedEffect(flight) { snapshotFlow { flight.isUnderway }.collect { latestOnFlying(it) } }
    val frame = remember(showing?.lastFrame) { showing?.lastFrame?.let(::BitmapPainter) }
    val frameOf = { media: MediaData -> frame.takeIf { media.contentUri == showing?.contentUri } }
    val player = showing?.player.takeUnless { flight.isLeaving(size) }
    flight.FlyOnChange(size, items, MaterialTheme.motionScheme.flightBounds())
    val anchor = remember(gridState) { GridAnchor(gridState, size) }
    HoldAPhoto(anchor, items, size, cells, padding, gridState)
    val shared = LocalSharedTransitionScope.current
    val latest by rememberUpdatedState(items)
    val inFlight = with(flight) { Modifier.opensWhatIsTouched { index -> latest.getOrNull(index)?.let { onOpenViewer(it.id) } } }
    val latestSize by rememberUpdatedState(size)
    val latestOnChooseSize by rememberUpdatedState(onChooseSize)
    val touched = Modifier
        .pinchable(size = { latestSize }, onStart = { anchor.hold(it, latest) }, onSize = { latestOnChooseSize(it) })
        .then(inFlight)
    LazyVerticalGrid(cells, touched.drawWithContent { with(flight) { drawPhotos(items, gap, empty, shared?.isTransitionActive == true, frameOf) } }, state = gridState, contentPadding = padding) {
        itemsIndexed(items, key = { _, media -> media.id.value }) { index, media ->
            key(size) { Thumbnail(media, index, flight, player.takeIf { media.contentUri == showing?.contentUri }, frameOf(media), onSwitchSound) { onOpenViewer(media.id) } }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(with(LocalDensity.current) { menuHeight.toDp() })) }
    }
    flight.TouchedOnItsWayOut(items, gap, frameOf) { media, picture, place ->
        Image(
            painter = picture,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = place
                .sharedMedia(media.id, FlightLayer.Thumbnail)
                .drawWithContent { if (shared?.isTransitionActive == true) drawContent() },
        )
    }
}

@Composable
private fun HoldAPhoto(anchor: GridAnchor, items: List<MediaData>, size: ThumbnailSize, cells: GridCells, padding: PaddingValues, gridState: LazyGridState) {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    DisposableEffect(size) {
        val cellHeight = with(density) {
            val sides = (padding.calculateLeftPadding(direction) + padding.calculateRightPadding(direction)).roundToPx()
            with(cells) { calculateCrossAxisCellSizes(gridState.layoutInfo.viewportSize.width - sides, spacing = 0) }.first()
        }
        anchor.onSize(size, items, cellHeight)
        onDispose {}
    }
    LaunchedEffect(anchor) {
        snapshotFlow { gridState.isScrollInProgress }.filter { it }.collect { anchor.release() }
    }
}

@Composable
private fun Thumbnail(media: MediaData, index: Int, flight: GridFlight, player: Player?, frame: Painter?, onSwitchSound: () -> Unit, onClick: () -> Unit) {
    DisposableEffect(flight, media.id) { onDispose { flight.forget(media.id) } }
    val isOnItsWayOut by remember(flight, index) { derivedStateOf { flight.isOnItsWayOut(index) } }
    val context = LocalPlatformContext.current
    val description = media.description()
    Box(Modifier.padding(Spacing.aroundPhoto)) {
        AsyncImage(
            model = remember(media) { gridPhotoRequest(context, media) },
            contentDescription = description.takeIf { player == null },
            onSuccess = { flight.show(media.id, it.painter) },
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .clickable(onClick = onClick)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .aspectRatio(1f)
                .then(with(flight) { Modifier.whereItIsSeen(index) })
                .then(if (isOnItsWayOut) Modifier else Modifier.sharedMedia(media.id, FlightLayer.Thumbnail))
                .covered(frame),
        )
        if (player != null) {
            PlayingVideo(player, description, onClick, Modifier.matchParentSize()) {
                AsyncImage(
                    model = remember(media) { gridPhotoRequest(context, media) },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize().covered(frame),
                )
            }
        }
        val corner = Modifier.align(Alignment.TopEnd).padding(Spacing.insidePhoto)
        when {
            media.isVideo -> VideoMark(media, corner)
            media.versions > 1 -> VersionCount(media.versions, corner)
        }
        if (player != null) SoundSwitch(player, onSwitchSound, Modifier.align(Alignment.BottomEnd))
    }
}

private fun Modifier.covered(frame: Painter?): Modifier = drawWithContent {
    if (frame == null) drawContent() else drawPhoto(frame, size.toRect())
}

@Composable
private fun MediaData.description(): String = when {
    isVideo -> spokenLength()?.let { stringResource(R.string.video_with_length, id.value, it) } ?: stringResource(R.string.video, id.value)
    versions > 1 -> pluralStringResource(R.plurals.photo_with_versions, versions, id.value, versions)
    else -> stringResource(R.string.photo, id.value)
}

@OptIn(UnstableApi::class)
@Composable
private fun SoundSwitch(player: Player, onClick: () -> Unit, modifier: Modifier) {
    val colors = IconButtonDefaults.filledTonalIconButtonColors()
    MuteButton(
        player = player,
        modifier = modifier.minimumInteractiveComponentSize().size(IconButtonDefaults.extraSmallContainerSize()),
        iconSize = IconButtonDefaults.extraSmallIconSize,
        colors = colors,
        tint = colors.contentColor,
        onClick = { onClick() },
    )
}

@Composable
private fun VersionCount(versions: Int, modifier: Modifier) {
    Badge(modifier.clearAndSetSemantics {}, containerColor = MaterialTheme.colorScheme.secondaryContainer) { Text(stringResource(R.string.version_count, versions)) }
}

@Composable
private fun VideoMark(video: MediaData, modifier: Modifier) {
    Badge(modifier.clearAndSetSemantics {}, containerColor = MaterialTheme.colorScheme.secondaryContainer) {
        Icon(painterResource(R.drawable.play), contentDescription = null, Modifier.size(with(LocalDensity.current) { LocalTextStyle.current.lineHeight.toDp() }))
        video.shownLength()?.let { Text(it) }
    }
}

val ThumbnailSize.smallestCell: Dp
    get() = when (this) {
        ThumbnailSize.Small -> 88.dp
        ThumbnailSize.Medium -> 118.dp
        ThumbnailSize.Large -> 176.dp
    }
