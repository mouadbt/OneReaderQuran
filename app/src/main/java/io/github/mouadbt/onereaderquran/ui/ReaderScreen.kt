package io.github.mouadbt.onereaderquran.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mouadbt.onereaderquran.AppViewModel
import io.github.mouadbt.onereaderquran.R
import io.github.mouadbt.onereaderquran.data.ArabicSearch
import io.github.mouadbt.onereaderquran.data.Ayah
import io.github.mouadbt.onereaderquran.data.Pos
import io.github.mouadbt.onereaderquran.data.Quran
import io.github.mouadbt.onereaderquran.data.ThemeMode
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The ayahs of one Mushaf page (within one surah), with the character range of each ayah. */
private class Chunk(val page: Int, val ayahs: List<Ayah>, val text: AnnotatedString, val ranges: List<IntRange>)

/**
 * Builds the text shown for each page. Each ayah's text is appended exactly as stored; only a
 * non-breaking space and the ayah number ornament ﴿n﴾ are added after it.
 */
private fun buildChunks(quran: Quran, sura: Int): List<Chunk> {
    val out = ArrayList<Chunk>()
    var page = -1
    var cur = ArrayList<Ayah>()
    fun flush() {
        if (cur.isEmpty()) return
        val b = AnnotatedString.Builder()
        val ranges = ArrayList<IntRange>(cur.size)
        for (a in cur) {
            val start = b.length
            b.append(quran.bodyOf(a))
            b.append(' ')
            b.append("﴿" + ArabicSearch.arabicDigits(a.aya) + "﴾")
            ranges += start until b.length
            b.append(' ')
        }
        out += Chunk(page, cur, b.toAnnotatedString(), ranges)
        cur = ArrayList()
    }
    for (a in quran.ayahsOf(sura)) {
        val p = quran.pageOf(Pos(a.sura, a.aya))
        if (p != page) {
            flush(); page = p
        }
        cur += a
    }
    flush()
    return out
}

private enum class Panel { NONE, BRIGHTNESS, TEXT }

@Composable
fun ReaderScreen(vm: AppViewModel, quran: Quran, target: Pos) {
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val sura = target.sura
    val s = quran.sura(sura)
    val chunks = remember(sura) { buildChunks(quran, sura) }
    val chunkStart = if (quran.hasBasmalaHeader(sura)) 2 else 1
    val targetChunk = chunks.indexOfFirst { c -> c.ayahs.any { it.aya == target.aya } }.coerceAtLeast(0)
    val listState = rememberSaveable(target, saver = LazyListState.Saver) {
        LazyListState(if (target.aya > 1) chunkStart + targetChunk else 0)
    }
    var scrolledToTarget by rememberSaveable(target) { mutableStateOf(false) }
    val layouts = remember(sura) { mutableStateMapOf<Int, TextLayoutResult>() }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val searchFocus = remember { FocusRequester() }

    var selected by remember(target) { mutableStateOf<Pos?>(null) }
    var menu by remember(target) { mutableStateOf<Triple<Int, Ayah, Offset>?>(null) }
    var sheetFor by remember { mutableStateOf<Pos?>(null) }
    var panel by remember { mutableStateOf(Panel.NONE) }
    var barVisible by remember { mutableStateOf(true) }

    // Scroll to the exact ayah once its page has been laid out.
    LaunchedEffect(target) {
        if (target.aya <= 1 || scrolledToTarget) return@LaunchedEffect
        val l = snapshotFlow { layouts[targetChunk] }.filterNotNull().first()
        val r = chunks[targetChunk].ranges[chunks[targetChunk].ayahs.indexOfFirst { it.aya == target.aya }.coerceAtLeast(0)]
        val top = l.getLineTop(l.getLineForOffset(r.first)).roundToInt()
        listState.scrollToItem(chunkStart + targetChunk, top)
        scrolledToTarget = true
    }

    // The ayah at the top of the screen.
    val currentAya by remember(listState) {
        derivedStateOf {
            val ci = listState.firstVisibleItemIndex - chunkStart
            when {
                ci < 0 -> 1
                ci >= chunks.size -> s.ayas
                else -> {
                    val c = chunks[ci]
                    val l = layouts[ci]
                    if (l == null) c.ayahs.first().aya else {
                        val line = l.getLineForVerticalPosition(listState.firstVisibleItemScrollOffset.toFloat())
                        val off = l.getLineStart(line)
                        val k = c.ranges.indexOfFirst { off <= it.last }
                        c.ayahs[if (k < 0) c.ayahs.size - 1 else k].aya
                    }
                }
            }
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { currentAya }.distinctUntilChanged().collectLatest {
            delay(700)
            vm.prefs.setLastRead(Pos(sura, it))
        }
    }

    // Keep screen on and brightness, only while this screen is shown.
    val activity = context as? Activity
    DisposableEffect(settings.keepScreenOn) {
        if (settings.keepScreenOn) activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    DisposableEffect(settings.brightness) {
        activity?.window?.let { w ->
            w.attributes = w.attributes.apply { screenBrightness = settings.brightness }
        }
        onDispose {
            activity?.window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = -1f } }
        }
    }

    val hideOnScroll by rememberUpdatedState(settings.hideBarOnScroll)
    val scrollConn = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!hideOnScroll) {
                    barVisible = true
                } else if (available.y < -4f) {
                    barVisible = false; panel = Panel.NONE
                } else if (available.y > 4f) {
                    barVisible = true
                }
                return Offset.Zero
            }
        }
    }
    val atEnd by remember(listState) { derivedStateOf { !listState.canScrollForward } }

    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = drawer.isOpen,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(344.dp),
                drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                drawerContainerColor = cs.surface,
                windowInsets = WindowInsets(0, 0, 0, 0),
            ) {
                Column(
                    Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.quran_title), style = MaterialTheme.typography.displaySmall, color = cs.onSurface, modifier = Modifier.weight(1f))
                        RoundIconButton(AppIcons.Close, stringResource(R.string.close), cs.surfaceContainerHigh, { scope.launch { drawer.close() } })
                    }
                    BrowsePane(
                        vm = vm,
                        quran = quran,
                        currentSura = sura,
                        onOpen = { p -> scope.launch { drawer.close() }; vm.open(p) },
                        modifier = Modifier.weight(1f),
                        searchPlaceholder = stringResource(R.string.search_surah_hint),
                        tabTextSize = 13,
                        focusRequester = searchFocus,
                    )
                }
            }
        },
    ) {
        Box(Modifier.fillMaxSize().background(cs.surface)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().nestedScroll(scrollConn),
            ) {
                item(key = "header") {
                    val pos = Pos(sura, currentAya)
                    ReaderHeader(
                        quran = quran,
                        sura = sura,
                        info = stringResource(R.string.reader_info, quran.juzOf(pos), quran.hizbOf(pos), quran.pageOf(pos)),
                        progress = currentAya.toFloat() / s.ayas,
                        onList = { scope.launch { drawer.open() } },
                        onSearch = {
                            scope.launch {
                                drawer.open()
                                runCatching { searchFocus.requestFocus() }
                            }
                        },
                    )
                }
                if (quran.hasBasmalaHeader(sura)) {
                    item(key = "basmala") {
                        Text(
                            quran.basmalaHeader(sura),
                            fontFamily = QuranFont,
                            fontSize = (settings.textSize + 2).sp,
                            lineHeight = ((settings.textSize + 2) * 2f).sp,
                            textAlign = TextAlign.Center,
                            style = TextStyle(textDirection = TextDirection.Rtl),
                            color = cs.onSurface,
                            modifier = Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 20.dp),
                        )
                    }
                }
                itemsIndexed(chunks, key = { i, _ -> "c$i" }) { i, c ->
                    Column {
                        if (i > 0 || chunks.size > 1) PageMark(c.page)
                        Box {
                            val selIdx = selected?.let { p -> c.ayahs.indexOfFirst { it.sura == p.sura && it.aya == p.aya } } ?: -1
                            AyahText(
                                chunk = c,
                                selectedIndex = selIdx,
                                fontSize = settings.textSize,
                                onLayout = { layouts[i] = it },
                                onLongPress = { a, off ->
                                    selected = Pos(a.sura, a.aya)
                                    menu = Triple(i, a, off)
                                },
                                onTap = {
                                    selected = null
                                    barVisible = true
                                },
                            )
                            val m = menu
                            if (m != null && m.first == i) {
                                AyahMenu(
                                    at = m.third,
                                    onDismiss = { menu = null; selected = null },
                                    onBookmark = { menu = null; sheetFor = Pos(m.second.sura, m.second.aya) },
                                    onCopy = {
                                        copyAyah(context, quran, m.second)
                                        menu = null; selected = null
                                    },
                                    onShare = {
                                        shareAyah(context, quran, m.second)
                                        menu = null; selected = null
                                    },
                                )
                            }
                        }
                    }
                }
                item(key = "footer") {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 24.dp).navigationBarsPadding().padding(bottom = 120.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (sura < 114) {
                            val interaction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = { vm.open(Pos(sura + 1, 1)) },
                                shape = morphShape(interaction, 26.dp),
                                color = cs.surfaceContainerHigh,
                                interactionSource = interaction,
                                modifier = Modifier.pressScale(interaction),
                            ) {
                                Row(
                                    Modifier.height(52.dp).padding(start = 22.dp, end = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        stringResource(R.string.next_surah, suraTitle(quran.sura(sura + 1))),
                                        fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                    )
                                    Icon(AppIcons.Arrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Once the header has scrolled away, keep the text from running under the status bar.
            val pastHeader by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
            val scrim by animateFloatAsState(if (pastHeader) 1f else 0f, label = "statusScrim")
            Box(
                Modifier.fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .alpha(scrim)
                    .background(cs.surface),
            )

            // Tap outside closes an open panel.
            if (panel != Panel.NONE) {
                Box(
                    Modifier.fillMaxSize().clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { panel = Panel.NONE },
                )
            }

            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AnimatedVisibility(panel != Panel.NONE, enter = fadeIn() + slideInVertically { it / 4 }, exit = fadeOut() + slideOutVertically { it / 4 }) {
                    Surface(
                        modifier = Modifier.widthIn(max = 360.dp).padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(28.dp),
                        color = cs.surfaceContainerHigh,
                        shadowElevation = 6.dp,
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (panel == Panel.TEXT) {
                                TextSizeControl(quran, settings.textSize) { v -> vm.prefs.update { it.copy(textSize = v) } }
                            } else {
                                BrightnessControl(
                                    brightness = settings.brightness,
                                    theme = settings.theme,
                                    onBrightness = { v -> vm.prefs.update { it.copy(brightness = v) } },
                                    onTheme = { t -> vm.prefs.update { it.copy(theme = t) } },
                                )
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    visible = barVisible || atEnd || panel != Panel.NONE,
                    enter = fadeIn() + slideInVertically { it },
                    exit = fadeOut() + slideOutVertically { it },
                ) {
                    ReadingNav(
                        onSave = { sheetFor = selected ?: Pos(sura, currentAya) },
                        onBrightness = { panel = if (panel == Panel.BRIGHTNESS) Panel.NONE else Panel.BRIGHTNESS },
                        onTextSize = { panel = if (panel == Panel.TEXT) Panel.NONE else Panel.TEXT },
                    )
                }
            }
        }
    }

    sheetFor?.let { p ->
        BookmarkSheet(vm, quran, p, onDismiss = { sheetFor = null; selected = null })
    }
}

/** Grey rounded header panel: surah list, position, search, burst-shaped number, title, wavy progress. */
@Composable
private fun ReaderHeader(
    quran: Quran,
    sura: Int,
    info: String,
    progress: Float,
    onList: () -> Unit,
    onSearch: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val s = quran.sura(sura)
    val title = suraTitle(s)
    Surface(
        color = cs.surfaceContainerHigh,
        shape = RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(AppIcons.List, stringResource(R.string.open_surah_list), cs.surface, onList)
                Text(
                    info,
                    fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
                RoundIconButton(AppIcons.Search, stringResource(R.string.search), cs.surface, onSearch)
            }
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ShapeBadge(sura.toString(), Shapes.Burst, 64.dp, cs.primary, cs.onPrimary, 24)
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.surah_label, sura, suraKind(s)).uppercase(),
                        style = OverlineStyle, color = cs.onSurfaceVariant,
                    )
                    val size = when {
                        title.length > 13 -> 24
                        title.length > 9 -> 28
                        else -> 36
                    }
                    Text(
                        title,
                        fontSize = size.sp, lineHeight = (size + 8).sp, fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.5).sp, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!isArabicUi()) {
                    Text(s.name, fontFamily = QuranFont, fontSize = 30.sp, color = cs.onSurface, style = TextStyle(textDirection = TextDirection.Rtl))
                }
            }
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WavyProgress(progress, cs.onSurface, cs.surface, Modifier.weight(1f))
                Text("${(progress * 100).roundToInt()}%", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
            }
        }
    }
}

@Composable
private fun PageMark(page: Int) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalDivider(Modifier.weight(1f), color = cs.outlineVariant)
        Text(page.toString(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant)
        HorizontalDivider(Modifier.weight(1f), color = cs.outlineVariant)
    }
}

/** One page of ayahs. Long-press an ayah to open its menu. */
@Composable
private fun AyahText(
    chunk: Chunk,
    selectedIndex: Int,
    fontSize: Int,
    onLayout: (TextLayoutResult) -> Unit,
    onLongPress: (Ayah, Offset) -> Unit,
    onTap: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val text = remember(chunk, selectedIndex, cs.onPrimary) {
        if (selectedIndex < 0) chunk.text else {
            val r = chunk.ranges[selectedIndex]
            AnnotatedString.Builder(chunk.text).apply {
                addStyle(SpanStyle(color = cs.onPrimary), r.first, r.last + 1)
            }.toAnnotatedString()
        }
    }
    val longPress by rememberUpdatedState(onLongPress)
    val tap by rememberUpdatedState(onTap)
    val highlight = cs.primary
    Text(
        text = text,
        style = TextStyle(
            fontFamily = QuranFont,
            fontSize = fontSize.sp,
            lineHeight = (fontSize * 2.8f).sp,
            textAlign = TextAlign.Justify,
            textDirection = TextDirection.Rtl,
            color = cs.onSurface,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        ),
        onTextLayout = {
            layout = it
            onLayout(it)
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp)
            .drawBehind {
                val l = layout ?: return@drawBehind
                if (selectedIndex < 0) return@drawBehind
                val r = chunk.ranges[selectedIndex]
                val path = l.getPathForRange(r.first, r.last + 1)
                drawPath(path, highlight)
                drawPath(path, highlight, style = Stroke(width = 12.dp.toPx(), join = StrokeJoin.Round))
            }
            .pointerInput(chunk) {
                detectTapGestures(
                    onLongPress = { off ->
                        val l = layout ?: return@detectTapGestures
                        val o = l.getOffsetForPosition(off)
                        val k = chunk.ranges.indexOfFirst { o <= it.last }
                        if (k >= 0) longPress(chunk.ayahs[k], off)
                    },
                    onTap = { tap() },
                )
            },
    )
}

/** Long-press menu: save bookmark, copy, share (no other ayah actions in the app). */
@Composable
private fun AyahMenu(at: Offset, onDismiss: () -> Unit, onBookmark: () -> Unit, onCopy: () -> Unit, onShare: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val dir = LocalLayoutDirection.current
    val w = with(density) { 216.dp.toPx() }
    val x = (at.x - w / 2f).coerceAtLeast(0f) + with(density) { 28.dp.toPx() }
    val y = at.y + with(density) { 28.dp.toPx() }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Popup(
            alignment = Alignment.TopStart,
            offset = IntOffset(x.roundToInt(), y.roundToInt()),
            onDismissRequest = onDismiss,
            properties = PopupProperties(focusable = true),
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                Surface(
                    modifier = Modifier.width(216.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = cs.surfaceContainerHigh,
                    shadowElevation = 6.dp,
                ) {
                    Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MenuItem(AppIcons.Bookmark, stringResource(R.string.save_bookmark), RoundedCornerShape(16.dp, 16.dp, 4.dp, 4.dp), onBookmark)
                        MenuItem(AppIcons.Copy, stringResource(R.string.copy_ayah), RoundedCornerShape(4.dp), onCopy)
                        MenuItem(AppIcons.Share, stringResource(R.string.share_ayah), RoundedCornerShape(4.dp, 4.dp, 16.dp, 16.dp), onShare)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, shape: RoundedCornerShape, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(48.dp).pressScale(interaction),
        shape = shape,
        color = cs.surfaceContainerLowest,
        interactionSource = interaction,
    ) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/**
 * The reading nav from the design. Must not change: black "Save" pill, then the joined
 * brightness / text-size pair; 52dp tall; always laid out left to right.
 */
@Composable
private fun ReadingNav(onSave: () -> Unit, onBrightness: () -> Unit, onTextSize: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val saveLabel = stringResource(R.string.bookmark_this)
    val brightLabel = stringResource(R.string.brightness)
    val textLabel = stringResource(R.string.text_size)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                onClick = onSave,
                modifier = Modifier.height(52.dp).semantics { contentDescription = saveLabel },
                shape = RoundedCornerShape(26.dp),
                color = cs.primary,
                contentColor = cs.onPrimary,
            ) {
                Row(
                    Modifier.padding(start = 18.dp, end = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(AppIcons.Bookmark, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(stringResource(R.string.save), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Surface(
                    onClick = onBrightness,
                    modifier = Modifier.width(56.dp).height(52.dp).semantics { contentDescription = brightLabel },
                    shape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp, topEnd = 10.dp, bottomEnd = 10.dp),
                    color = cs.primary,
                    contentColor = cs.onPrimary,
                ) {
                    Box(contentAlignment = Alignment.Center) { Icon(AppIcons.Sun, contentDescription = null, modifier = Modifier.size(22.dp)) }
                }
                Surface(
                    onClick = onTextSize,
                    modifier = Modifier.width(56.dp).height(52.dp).semantics { contentDescription = textLabel },
                    shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 26.dp, bottomEnd = 26.dp),
                    color = cs.primary,
                    contentColor = cs.onPrimary,
                ) {
                    Box(contentAlignment = Alignment.Center) { Icon(AppIcons.TextSize, contentDescription = null, modifier = Modifier.size(22.dp)) }
                }
            }
        }
    }
}

@Composable
private fun BrightnessControl(brightness: Float, theme: ThemeMode, onBrightness: (Float) -> Unit, onTheme: (ThemeMode) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(AppIcons.Sun, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Slider(
            value = if (brightness < 0f) 0.5f else brightness,
            onValueChange = { onBrightness(it.coerceIn(0.05f, 1f)) },
            valueRange = 0.05f..1f,
            modifier = Modifier.weight(1f),
        )
        val auto = brightness < 0f
        Surface(
            onClick = { onBrightness(if (auto) 0.5f else -1f) },
            shape = RoundedCornerShape(20.dp),
            color = if (auto) cs.primary else cs.surfaceContainerLowest,
            contentColor = if (auto) cs.onPrimary else cs.onSurface,
        ) {
            Text(stringResource(R.string.auto_brightness), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
        }
    }
    Text(stringResource(R.string.theme), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
    ConnectedGroup(
        options = listOf(stringResource(R.string.theme_light), stringResource(R.string.theme_dark), stringResource(R.string.theme_system)),
        selected = theme.ordinal,
        onSelect = { onTheme(ThemeMode.entries[it]) },
    )
}

private fun ayahShareText(quran: Quran, a: Ayah): String {
    val s = quran.sura(a.sura)
    return quran.bodyOf(a) + " ﴿" + ArabicSearch.arabicDigits(a.aya) + "﴾\n— ${s.name} (${s.tname}) ${a.sura}:${a.aya}"
}

private fun copyAyah(context: Context, quran: Quran, a: Ayah) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("ayah", ayahShareText(quran, a)))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
    }
}

private fun shareAyah(context: Context, quran: Quran, a: Ayah) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, ayahShareText(quran, a))
    }
    context.startActivity(Intent.createChooser(send, null))
}
