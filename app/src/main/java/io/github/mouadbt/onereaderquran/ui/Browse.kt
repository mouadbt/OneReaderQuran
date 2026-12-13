package io.github.mouadbt.onereaderquran.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mouadbt.onereaderquran.AppViewModel
import io.github.mouadbt.onereaderquran.R
import io.github.mouadbt.onereaderquran.data.ArabicSearch
import io.github.mouadbt.onereaderquran.data.Ayah
import io.github.mouadbt.onereaderquran.data.Pos
import io.github.mouadbt.onereaderquran.data.Quran
import io.github.mouadbt.onereaderquran.data.Sura
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun isArabicUi(): Boolean = LocalConfiguration.current.locales[0].language == "ar"

@Composable
fun suraTitle(s: Sura): String = if (isArabicUi()) s.name else s.tname

@Composable
fun suraKind(s: Sura): String = stringResource(if (s.isMeccan) R.string.meccan else R.string.medinan)

/** Connected list shape: 16dp at the ends of a run, 4dp inside, 20dp for the highlighted row. */
fun rowShape(index: Int, count: Int, current: Int): Shape {
    if (index == current) return RoundedCornerShape(20.dp)
    val top: Dp = if (index == 0 || index - 1 == current) 16.dp else 4.dp
    val bottom: Dp = if (index == count - 1 || index + 1 == current) 16.dp else 4.dp
    return RoundedCornerShape(top, top, bottom, bottom)
}

/** One list row: number badge, title, subtitle, Arabic name at the end. */
@Composable
fun ListRow(
    number: String,
    title: String,
    subtitle: String,
    trailingArabic: String?,
    shape: Shape,
    highlighted: Boolean,
    onClick: () -> Unit,
    height: Dp = 60.dp,
    trailing: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = height).pressScale(interaction),
        shape = shape,
        color = if (highlighted) cs.primary else cs.surfaceContainerLow,
        contentColor = if (highlighted) cs.onPrimary else cs.onSurface,
        interactionSource = interaction,
    ) {
        Row(
            Modifier.padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (highlighted) {
                ShapeBadge(number, Shapes.Cookie, 40.dp, cs.surface, cs.onSurface, 14)
            } else {
                Surface(Modifier.size(40.dp), shape = CircleShape, color = cs.surfaceContainerHigh) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(number, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = if (highlighted) cs.onPrimary.copy(alpha = 0.72f) else cs.onSurfaceVariant,
                )
            }
            if (trailingArabic != null) {
                Text(trailingArabic, fontFamily = ArabicFont, fontSize = 21.sp, style = TextStyle(textDirection = TextDirection.Rtl))
            }
            trailing?.invoke()
        }
    }
}

enum class BrowseTab { SURAH, JUZ, HIZB, BOOKMARKS }

/**
 * Search field, the Surah / Juz / Hizb / Bookmarks tabs and the list below them.
 * Used on the home screen and in the reader's surah drawer.
 */
@Composable
fun BrowsePane(
    vm: AppViewModel,
    quran: Quran,
    currentSura: Int?,
    onOpen: (Pos) -> Unit,
    modifier: Modifier = Modifier,
    searchPlaceholder: String = stringResource(R.string.search_hint),
    tabTextSize: Int = 14,
    focusRequester: FocusRequester = remember { FocusRequester() },
    lastReadCard: (LazyListScope.() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(bottom = 24.dp),
) {
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(BrowseTab.SURAH) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SearchField(query, { query = it }, searchPlaceholder, focusRequester = focusRequester)
        ConnectedGroup(
            options = listOf(
                stringResource(R.string.tab_surah), stringResource(R.string.tab_juz),
                stringResource(R.string.tab_hizb), stringResource(R.string.tab_bookmarks),
            ),
            selected = tab.ordinal,
            onSelect = { tab = BrowseTab.entries[it] },
            weights = listOf(1f, 1f, 1f, 1.45f),
            textStyle = { TextStyle(fontSize = tabTextSize.sp) },
        )
        Box(Modifier.weight(1f).clipToBounds()) {
            if (query.isNotBlank()) {
                SearchResults(quran, query, onOpen, contentPadding)
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    when (tab) {
                        BrowseTab.SURAH -> {
                            lastReadCard?.invoke(this)
                            surahItems(quran, currentSura, onOpen)
                        }
                        BrowseTab.JUZ -> juzItems(quran, currentSura, onOpen)
                        BrowseTab.HIZB -> hizbItems(quran, onOpen)
                        BrowseTab.BOOKMARKS -> bookmarkItems(vm, quran, onOpen)
                    }
                }
            }
        }
    }
}

private fun LazyListScope.surahItems(quran: Quran, currentSura: Int?, onOpen: (Pos) -> Unit) {
    val cur = (currentSura ?: 0) - 1
    itemsIndexed(quran.suras, key = { _, s -> "s${s.index}" }) { i, s ->
        ListRow(
            number = s.index.toString(),
            title = suraTitle(s),
            subtitle = suraKind(s) + " · " + pluralStringResource(R.plurals.ayah_count, s.ayas, s.ayas),
            trailingArabic = if (isArabicUi()) null else s.name,
            shape = rowShape(i, quran.suras.size, cur),
            highlighted = i == cur,
            onClick = { onOpen(Pos(s.index, 1)) },
        )
    }
}

private fun LazyListScope.juzItems(quran: Quran, currentSura: Int?, onOpen: (Pos) -> Unit) {
    val list = quran.meta.juzs
    itemsIndexed(list, key = { i, _ -> "j$i" }) { i, p ->
        val s = quran.sura(p.sura)
        ListRow(
            number = (i + 1).toString(),
            title = stringResource(R.string.juz_n, i + 1),
            subtitle = "${suraTitle(s)} ${p.sura}:${p.aya} · " + stringResource(R.string.page_n, quran.pageOf(p)),
            trailingArabic = if (isArabicUi()) null else s.name,
            shape = rowShape(i, list.size, -1),
            highlighted = false,
            onClick = { onOpen(p) },
        )
    }
}

private fun LazyListScope.hizbItems(quran: Quran, onOpen: (Pos) -> Unit) {
    val hizbs = quran.meta.quarters.filterIndexed { i, _ -> i % 4 == 0 }
    itemsIndexed(hizbs, key = { i, _ -> "h$i" }) { i, p ->
        val s = quran.sura(p.sura)
        ListRow(
            number = (i + 1).toString(),
            title = stringResource(R.string.hizb_n, i + 1),
            subtitle = "${suraTitle(s)} ${p.sura}:${p.aya} · " + stringResource(R.string.juz_n, quran.juzOf(p)),
            trailingArabic = if (isArabicUi()) null else s.name,
            shape = rowShape(i, hizbs.size, -1),
            highlighted = false,
            onClick = { onOpen(p) },
        )
    }
}

private fun LazyListScope.bookmarkItems(vm: AppViewModel, quran: Quran, onOpen: (Pos) -> Unit) {
    item(key = "bm") {
        val lists by vm.bookmarks.lists.collectAsStateWithLifecycle()
        val cs = MaterialTheme.colorScheme
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (lists.all { it.entries.isEmpty() }) {
                Text(
                    stringResource(R.string.no_bookmarks),
                    color = cs.onSurfaceVariant,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(16.dp),
                )
            }
            for (l in lists) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 4.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(l.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(pluralStringResource(R.plurals.ayah_count, l.entries.size, l.entries.size), fontSize = 12.sp, color = cs.onSurfaceVariant)
                    if (lists.size > 1) {
                        RoundIconButton(AppIcons.Trash, stringResource(R.string.delete_list), Color.Transparent, { vm.bookmarks.deleteList(l.id) }, tint = cs.onSurfaceVariant)
                    }
                }
                l.entries.forEachIndexed { i, e ->
                    val s = quran.sura(e.sura)
                    ListRow(
                        number = e.aya.toString(),
                        title = "${suraTitle(s)} ${e.sura}:${e.aya}",
                        subtitle = e.note.ifBlank { stringResource(R.string.page_n, quran.pageOf(e.pos)) },
                        trailingArabic = null,
                        shape = rowShape(i, l.entries.size, -1),
                        highlighted = false,
                        onClick = { onOpen(e.pos) },
                        trailing = {
                            RoundIconButton(AppIcons.Close, stringResource(R.string.remove), Color.Transparent, { vm.bookmarks.removeEntry(l.id, e.pos) }, tint = cs.onSurfaceVariant)
                        },
                    )
                }
            }
        }
    }
}

private data class Results(val refs: List<Pos>, val suras: List<Sura>, val ayahs: List<Ayah>, val more: Boolean)

private val REF = Regex("""^\s*(\d{1,3})\s*[:.\s/]\s*(\d{1,3})\s*$""")
private val PAGE = Regex("""^\s*(?:p|page|ص|صفحة|صفحه)\s*\.?\s*(\d{1,3})\s*$""", RegexOption.IGNORE_CASE)

private fun latinKey(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

@Composable
private fun SearchResults(quran: Quran, query: String, onOpen: (Pos) -> Unit, contentPadding: PaddingValues) {
    val folded = remember(quran) { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(quran) {
        if (folded.value == null) {
            folded.value = withContext(Dispatchers.Default) { quran.ayahs.map { ArabicSearch.fold(it.simple) } }
        }
    }
    var results by remember { mutableStateOf(Results(emptyList(), emptyList(), emptyList(), false)) }
    LaunchedEffect(query, folded.value) {
        delay(150)
        results = withContext(Dispatchers.Default) { search(quran, query, folded.value) }
    }
    val cs = MaterialTheme.colorScheme
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val total = results.refs.size + results.suras.size
        itemsIndexed(results.refs, key = { _, p -> "r${p.sura}:${p.aya}" }) { i, p ->
            val s = quran.sura(p.sura)
            ListRow(
                number = p.sura.toString(),
                title = stringResource(R.string.go_to, suraTitle(s), "${p.sura}:${p.aya}"),
                subtitle = stringResource(R.string.page_n, quran.pageOf(p)),
                trailingArabic = if (isArabicUi()) null else s.name,
                shape = rowShape(i, total, -1),
                highlighted = false,
                onClick = { onOpen(p) },
            )
        }
        itemsIndexed(results.suras, key = { _, s -> "rs${s.index}" }) { i, s ->
            ListRow(
                number = s.index.toString(),
                title = suraTitle(s),
                subtitle = suraKind(s) + " · " + pluralStringResource(R.plurals.ayah_count, s.ayas, s.ayas),
                trailingArabic = if (isArabicUi()) null else s.name,
                shape = rowShape(results.refs.size + i, total, -1),
                highlighted = false,
                onClick = { onOpen(Pos(s.index, 1)) },
            )
        }
        if (results.ayahs.isNotEmpty()) {
            item(key = "ah") {
                Text(
                    stringResource(R.string.ayahs_header),
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 6.dp),
                )
            }
        }
        itemsIndexed(results.ayahs, key = { _, a -> "a${a.sura}:${a.aya}" }) { i, a ->
            val s = quran.sura(a.sura)
            val interaction = remember { MutableInteractionSource() }
            Surface(
                onClick = { onOpen(Pos(a.sura, a.aya)) },
                modifier = Modifier.fillMaxWidth().pressScale(interaction),
                shape = rowShape(i, results.ayahs.size, -1),
                color = cs.surfaceContainerLow,
                interactionSource = interaction,
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text("${suraTitle(s)} ${a.sura}:${a.aya}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant)
                    Text(
                        a.text,
                        fontFamily = QuranFont,
                        fontSize = 19.sp,
                        lineHeight = 38.sp,
                        style = TextStyle(textDirection = TextDirection.Rtl, textAlign = TextAlign.Start),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        if (results.more) {
            item(key = "more") {
                Text(
                    stringResource(R.string.results_limited, MAX_AYAH_RESULTS),
                    fontSize = 12.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(16.dp),
                )
            }
        }
        if (total == 0 && results.ayahs.isEmpty()) {
            item(key = "none") {
                Text(stringResource(R.string.no_results), color = cs.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            }
        }
    }
}

private const val MAX_AYAH_RESULTS = 100

private fun search(quran: Quran, query: String, folded: List<String>?): Results {
    val q = query.trim()
    val refs = mutableListOf<Pos>()
    REF.find(q)?.let { m ->
        val s = m.groupValues[1].toInt()
        val a = m.groupValues[2].toInt()
        if (s in 1..114 && a in 1..quran.sura(s).ayas) refs += Pos(s, a)
    }
    PAGE.find(q)?.let { m ->
        val p = m.groupValues[1].toInt()
        if (p in 1..604) refs += quran.meta.pages[p - 1]
    }
    val suras = mutableListOf<Sura>()
    q.toIntOrNull()?.let { if (it in 1..114) suras += quran.sura(it) }
    if (q.toIntOrNull() == null) {
        val lk = latinKey(q)
        val fq = ArabicSearch.fold(q)
        for (s in quran.suras) {
            val hit = (lk.isNotEmpty() && (latinKey(s.tname).contains(lk) || latinKey(s.ename).contains(lk))) ||
                (ArabicSearch.hasArabic(q) && ArabicSearch.fold(s.name).contains(fq))
            if (hit && s !in suras) suras += s
        }
    }
    val ayahs = mutableListOf<Ayah>()
    var more = false
    if (folded != null && ArabicSearch.hasArabic(q)) {
        val fq = ArabicSearch.fold(q)
        if (fq.length >= 2) {
            for ((i, f) in folded.withIndex()) {
                if (f.contains(fq)) {
                    if (ayahs.size == MAX_AYAH_RESULTS) {
                        more = true; break
                    }
                    ayahs += quran.ayahs[i]
                }
            }
        }
    }
    return Results(refs, suras, ayahs, more)
}

/** Big black "Last read" card from the design, with the giant surah number on a cookie shape. */
@Composable
fun LastReadCard(quran: Quran, pos: Pos, onContinue: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val s = quran.sura(pos.sura)
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onContinue,
        modifier = Modifier.fillMaxWidth().height(168.dp).pressScale(interaction),
        shape = morphShape(interaction, 40.dp),
        color = cs.primary,
        contentColor = cs.onPrimary,
        interactionSource = interaction,
    ) {
        Box(Modifier.fillMaxSize()) {
            Surface(
                Modifier.align(Alignment.TopEnd).offset(x = 54.dp, y = (-46).dp).size(220.dp),
                shape = Shapes.Cookie,
                color = cs.onPrimary.copy(alpha = 0.09f),
            ) {}
            Text(
                pos.sura.toString(),
                fontSize = 96.sp,
                lineHeight = 112.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 30.dp, top = 6.dp),
            )
            Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(stringResource(R.string.last_read), style = OverlineStyle, color = cs.onPrimary.copy(alpha = 0.72f))
                    Text(suraTitle(s), fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.ayah_page, pos.aya, quran.pageOf(pos)),
                        fontSize = 14.sp, lineHeight = 20.sp, color = cs.onPrimary.copy(alpha = 0.72f),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    WavyProgress(
                        progress = pos.aya.toFloat() / s.ayas,
                        color = cs.onPrimary,
                        track = cs.onPrimary.copy(alpha = 0.22f),
                        modifier = Modifier.weight(1f),
                    )
                    Surface(shape = RoundedCornerShape(26.dp), color = cs.surface, contentColor = cs.primary) {
                        Row(
                            Modifier.height(52.dp).padding(start = 22.dp, end = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(stringResource(R.string.continue_reading), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Icon(AppIcons.Arrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}
