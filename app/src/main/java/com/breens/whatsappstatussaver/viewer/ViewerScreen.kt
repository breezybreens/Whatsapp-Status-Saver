package com.breens.whatsappstatussaver.viewer

import android.app.Activity
import android.content.ActivityNotFoundException
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.breens.whatsappstatussaver.R
import com.breens.whatsappstatussaver.core.design.StatusesSaverTheme
import com.breens.whatsappstatussaver.core.design.timeAgo
import com.breens.whatsappstatussaver.core.media.VideoDurations
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.preferences.domain.ThemeMode
import io.github.joelkanyi.jenga.component.button.JengaIconButton
import io.github.joelkanyi.jenga.component.button.JengaIconButtonVariant
import io.github.joelkanyi.jenga.component.feedback.JengaSnackbarHost
import io.github.joelkanyi.jenga.component.feedback.JengaSnackbarTone
import io.github.joelkanyi.jenga.component.feedback.rememberJengaSnackbarHostState
import io.github.joelkanyi.jenga.component.icon.JengaIcon
import io.github.joelkanyi.jenga.component.image.JengaImage
import io.github.joelkanyi.jenga.component.image.JengaImageFit
import io.github.joelkanyi.jenga.component.slider.JengaSlider
import io.github.joelkanyi.jenga.component.text.JengaText
import io.github.joelkanyi.jenga.theme.JengaTheme
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val Muted = Color(0xFFB8C2BF)
private val Glass = Color.White.copy(alpha = 0.1f)

/**
 * The full-screen viewer (spec 2.2).
 *
 * Built on a foundation [HorizontalPager] rather than Jenga's image viewer, which can't hide its
 * chrome on tap, show our two-line header, or host a video page.
 */
@Composable
fun ViewerScreen(onClose: () -> Unit, viewModel: ViewerViewModel = hiltViewModel()) {
    // Photos and videos read best on black, whatever the app theme.
    StatusesSaverTheme(mode = ThemeMode.Dark) {
        Viewer(onClose = onClose, viewModel = viewModel)
    }
}

@Composable
private fun Viewer(onClose: () -> Unit, viewModel: ViewerViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Resources from LocalResources, so a language change recomposes with the new strings.
    val resources = LocalResources.current
    val currentOnClose by rememberUpdatedState(onClose)
    val snackbarHostState = rememberJengaSnackbarHostState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ViewerEffect.Close -> currentOnClose()

                is ViewerEffect.Launch -> try {
                    context.startActivity(effect.intent)
                } catch (_: ActivityNotFoundException) {
                    launch {
                        snackbarHostState.showSnackbar(
                            message = resources.getString(R.string.statuses_empty_missing_title),
                            tone = JengaSnackbarTone.Error,
                        )
                    }
                }

                is ViewerEffect.Message -> launch {
                    snackbarHostState.showSnackbar(
                        message = effect.text.asString(resources),
                        tone = if (effect.isError) JengaSnackbarTone.Error else JengaSnackbarTone.Success,
                    )
                }
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onStop() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onStart() }
    SystemBars(chromeVisible = state.chromeVisible)

    if (state.items.isEmpty()) {
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }

    val pagerState = rememberPagerState(initialPage = state.page) { state.items.size }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.distinctUntilChanged().collect(viewModel::onPageShown)
    }

    // Swipe-down to dismiss: how far the page has been dragged.
    val dismiss = remember { Animatable(0f) }
    val dismissThreshold = with(LocalDensity.current) { 120.dp.toPx() }
    val dismissProgress = (abs(dismiss.value) / (dismissThreshold * 2)).coerceIn(0f, 1f)
    val zoomStates = remember { mutableMapOf<Int, ZoomState>() }
    val currentZoomed = zoomStates.getOrPut(pagerState.currentPage) { ZoomState() }.isZoomed

    BackHandler(onBack = onClose)
    val toggleLabel =
        stringResource(if (state.chromeVisible) R.string.viewer_hide_controls else R.string.viewer_show_controls)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 1f - dismissProgress)),
    ) {
        HorizontalPager(
            state = pagerState,
            key = { state.items[it].id },
            userScrollEnabled = !currentZoomed,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = dismiss.value
                    val shrink = 1f - dismissProgress * 0.2f
                    scaleX = shrink
                    scaleY = shrink
                },
        ) { page ->
            val item = state.items[page]
            val zoom = zoomStates.getOrPut(page) { ZoomState() }
            val isCurrent = page == state.page
            LaunchedEffect(isCurrent) { if (!isCurrent) zoom.reset() }
            Box(
                Modifier
                    .fillMaxSize()
                    // Tapping the photo toggles the controls; TalkBack needs it as an action.
                    .semantics {
                        onClick(label = toggleLabel) {
                            viewModel.toggleChrome()
                            true
                        }
                    }
                    .viewerGestures(
                        zoom = zoom,
                        zoomable = !item.isVideo,
                        onTap = viewModel::toggleChrome,
                        onDismissDrag = { dy -> scope.launch { dismiss.snapTo(dismiss.value + dy) } },
                        onDismissEnd = {
                            scope.launch {
                                if (abs(dismiss.value) > dismissThreshold) onClose() else dismiss.animateTo(0f)
                            }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (item.isVideo && isCurrent) {
                    VideoSurface(item = item, player = viewModel.player)
                } else {
                    JengaImage(
                        url = item.uri.toString(),
                        contentDescription = stringResource(
                            if (item.isVideo) R.string.viewer_kind_video else R.string.viewer_kind_photo,
                        ),
                        fit = JengaImageFit.Contain,
                        placeholderColor = Color.Black,
                        modifier = Modifier.fillMaxSize().zoomed(zoom),
                    )
                }
            }
        }

        val current = state.current ?: return@Box
        AnimatedVisibility(
            visible = state.chromeVisible && dismiss.value == 0f,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ViewerHeader(state = state, current = current, onClose = onClose)
        }

        AnimatedVisibility(
            visible = state.chromeVisible && dismiss.value == 0f,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .navigationBarsPadding(),
            ) {
                if (current.isVideo) {
                    VideoControls(viewModel = viewModel, muted = state.muted)
                }
                ThumbnailStrip(
                    items = state.items,
                    page = state.page,
                    onPick = { scope.launch { pagerState.animateScrollToPage(it) } },
                )
                ViewerActions(
                    saved = state.isSaved(current),
                    canSave = current.status != null,
                    saving = state.saving,
                    onRepost = viewModel::repost,
                    onShare = viewModel::share,
                    onSave = viewModel::save,
                )
            }
        }

        JengaSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 200.dp),
        )
    }
}

/** Light icons on the black viewer; with the chrome hidden, the system bars go too. */
@Composable
private fun SystemBars(chromeVisible: Boolean) {
    val view = LocalView.current
    val window = (view.context as? Activity)?.window ?: return
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    DisposableEffect(controller) {
        val lightStatus = controller.isAppearanceLightStatusBars
        val lightNavigation = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.isAppearanceLightStatusBars = lightStatus
            controller.isAppearanceLightNavigationBars = lightNavigation
        }
    }
    LaunchedEffect(chromeVisible) {
        if (chromeVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
private fun ViewerHeader(state: ViewerUiState, current: ViewerItem, onClose: () -> Unit) {
    val ago = timeAgo(LocalResources.current, current.lastModified, System.currentTimeMillis())
    val kind = stringResource(if (current.isVideo) R.string.viewer_kind_video else R.string.viewer_kind_photo)
    val details = listOfNotNull(
        stringResource(R.string.viewer_position, state.page + 1, state.items.size),
        kind,
        current.app?.let {
            stringResource(
                if (it ==
                    WhatsAppApp.Business
                ) {
                    R.string.app_business
                } else {
                    R.string.app_whatsapp
                },
            )
        },
    ).joinToString(" · ")

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.55f))
            .statusBarsPadding()
            .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
    ) {
        JengaIconButton(onClick = onClose, variant = JengaIconButtonVariant.Overlay) {
            JengaIcon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
        }
        Column(Modifier.weight(1f)) {
            JengaText(text = ago, style = JengaTheme.typography.titleMedium, color = Color.White)
            JengaText(text = details, style = JengaTheme.typography.bodySmall, color = Muted)
        }
        if (current.status != null && state.isSaved(current)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(JengaTheme.colors.brand.copy(alpha = 0.18f))
                    .padding(horizontal = 10.dp),
            ) {
                JengaText(
                    text = stringResource(R.string.viewer_saved),
                    style = JengaTheme.typography.label,
                    color = JengaTheme.colors.brand,
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(item: ViewerItem, player: Player) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // The first frame, until the player draws its own.
        JengaImage(
            url = item.uri.toString(),
            contentDescription = stringResource(R.string.viewer_kind_video),
            fit = JengaImageFit.Contain,
            placeholderColor = Color.Black,
            modifier = Modifier.fillMaxSize(),
        )
        AndroidView(
            factory = { context ->
                PlayerView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setKeepContentOnPlayerReset(false)
                    this.player = player
                }
            },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun VideoControls(viewModel: ViewerViewModel, muted: Boolean) {
    val player = viewModel.player
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(player.isPlaying) }
    var scrubbing by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(player) {
        while (true) {
            if (scrubbing == null) position = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.takeIf { it > 0 } ?: 0L
            playing = player.isPlaying
            delay(200)
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 8.dp),
    ) {
        JengaIconButton(onClick = viewModel::togglePlay) {
            JengaIcon(
                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(if (playing) R.string.viewer_pause else R.string.viewer_play),
                tint = Color.White,
            )
        }
        JengaText(text = VideoDurations.format(position), style = JengaTheme.typography.caption, color = Muted)
        JengaSlider(
            value = scrubbing ?: if (duration > 0) position.toFloat() / duration else 0f,
            onValueChange = {
                scrubbing = it
                viewModel.seekTo((it * duration).toLong())
            },
            modifier = Modifier
                .weight(1f)
                .semantics { stateDescription = VideoDurations.format(position) },
        )
        LaunchedEffect(scrubbing) {
            // JengaSlider has no "finished" callback: treat a quiet moment as the end of a drag.
            if (scrubbing != null) {
                delay(300)
                position = (scrubbing!! * duration).toLong()
                scrubbing = null
            }
        }
        JengaText(text = VideoDurations.format(duration), style = JengaTheme.typography.caption, color = Muted)
        JengaIconButton(onClick = viewModel::toggleMute) {
            JengaIcon(
                if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = stringResource(if (muted) R.string.viewer_unmute else R.string.viewer_mute),
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun ThumbnailStrip(items: List<ViewerItem>, page: Int, onPick: (Int) -> Unit) {
    val listState = rememberLazyListState()
    LaunchedEffect(page) {
        val visible = listState.layoutInfo.visibleItemsInfo
        if (visible.none {
                it.index == page && it.offset >= 0
            }
        ) {
            listState.animateScrollToItem((page - 2).coerceAtLeast(0))
        }
    }
    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
            val selected = index == page
            val label = stringResource(R.string.viewer_item, index + 1)
            Box(
                Modifier
                    // 48 dp wide: the minimum touch target (spec 2.1 R7); the prototype drew 44.
                    .width(48.dp)
                    .height(60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                        2.dp,
                        if (selected) JengaTheme.colors.brand else Color.Transparent,
                        RoundedCornerShape(8.dp),
                    )
                    .alpha(if (selected) 1f else 0.6f)
                    .selectable(selected = selected, role = Role.Tab) { onPick(index) }
                    .semantics { contentDescription = label },
            ) {
                JengaImage(
                    url = item.uri.toString(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(8.dp),
                    placeholderColor = Glass,
                )
            }
        }
    }
}

@Composable
private fun ViewerActions(
    saved: Boolean,
    canSave: Boolean,
    saving: Boolean,
    onRepost: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
    ) {
        ViewerAction(Icons.Outlined.Repeat, stringResource(R.string.viewer_repost), onRepost, Modifier.weight(1f))
        ViewerAction(Icons.Outlined.Share, stringResource(R.string.statuses_share), onShare, Modifier.weight(1f))
        if (canSave) {
            ViewerAction(
                icon = if (saved) Icons.Rounded.CheckCircle else Icons.Outlined.Download,
                label = stringResource(if (saved) R.string.viewer_saved else R.string.viewer_save),
                onClick = onSave,
                modifier = Modifier.weight(1f),
                primary = !saved,
                enabled = !saved && !saving,
            )
        }
    }
}

@Composable
private fun ViewerAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
) {
    val background = if (primary) JengaTheme.colors.brand else Glass
    val content = if (primary) JengaTheme.colors.onBrand else Color.White
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(60.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        JengaIcon(icon, contentDescription = null, tint = content, size = 20.dp)
        Spacer(Modifier.size(4.dp))
        JengaText(
            text = label,
            style = JengaTheme.typography.caption.copy(
                fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = content,
        )
    }
}
