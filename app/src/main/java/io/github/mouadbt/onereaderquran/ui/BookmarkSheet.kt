package io.github.mouadbt.onereaderquran.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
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
import io.github.mouadbt.onereaderquran.data.BookmarkList
import io.github.mouadbt.onereaderquran.data.Pos
import io.github.mouadbt.onereaderquran.data.Quran

/** "Save bookmark" sheet: put one ayah in several bookmark lists at once, with an optional note. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarkSheet(vm: AppViewModel, quran: Quran, pos: Pos, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val lists by vm.bookmarks.lists.collectAsStateWithLifecycle()
    var chosen by remember(pos) { mutableStateOf(vm.bookmarks.listsContaining(pos).ifEmpty { setOfNotNull(lists.firstOrNull()?.id) }) }
    var note by remember(pos) { mutableStateOf(vm.bookmarks.noteFor(pos)) }
    var naming by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    val ayah = quran.ayah(pos.sura, pos.aya)
    val s = quran.sura(pos.sura)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = cs.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.save_bookmark), style = MaterialTheme.typography.headlineSmall, color = cs.onSurface, modifier = Modifier.weight(1f))
                RoundIconButton(AppIcons.Close, stringResource(R.string.close), cs.surfaceContainerHigh, onDismiss)
            }

            // The ayah, shown in full (never cut), scrollable if long.
            Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerHigh) {
                Row(Modifier.padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShapeBadge(pos.aya.toString(), Shapes.Sunny, 40.dp, cs.primary, cs.onPrimary, 14)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState())) {
                            Text(
                                quran.bodyOf(ayah),
                                fontFamily = QuranFont,
                                fontSize = 17.sp,
                                lineHeight = 34.sp,
                                color = cs.onSurface,
                                style = TextStyle(textDirection = TextDirection.Rtl, textAlign = TextAlign.Start),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Text(
                            "${suraTitle(s)} · ${pos.sura}:${pos.aya} · " + stringResource(R.string.page_n, quran.pageOf(pos)),
                            fontSize = 12.sp, fontWeight = FontWeight.Medium, color = cs.onSurfaceVariant,
                        )
                    }
                }
            }

            // Lists, two per row, plus "New list".
            val tiles: List<BookmarkList?> = lists + listOf(null)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tiles.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { l ->
                            Box(Modifier.weight(1f)) {
                                if (l == null) {
                                    NewListTile { naming = true }
                                } else {
                                    ListTile(l, l.id in chosen) {
                                        chosen = if (l.id in chosen) chosen - l.id else chosen + l.id
                                    }
                                }
                            }
                        }
                        if (row.size == 1) Box(Modifier.weight(1f)) {}
                    }
                }
            }

            Surface(shape = RoundedCornerShape(26.dp), color = cs.surfaceContainerLowest) {
                Box(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterStart) {
                    if (note.isEmpty()) Text(stringResource(R.string.note_hint), color = cs.onSurfaceVariant, fontSize = 16.sp)
                    BasicTextField(
                        value = note,
                        onValueChange = { note = it.take(500) },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 16.sp, color = cs.onSurface),
                        cursorBrush = SolidColor(cs.onSurface),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Split button: save, plus a menu with "remove from all lists".
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(
                    onClick = {
                        vm.bookmarks.saveTo(chosen, pos, note)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp, topEnd = 8.dp, bottomEnd = 8.dp),
                    color = cs.primary,
                    contentColor = cs.onPrimary,
                ) {
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(AppIcons.Bookmark, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(
                            if (chosen.isEmpty()) stringResource(R.string.remove_from_all)
                            else pluralStringResource(R.plurals.save_to_n_lists, chosen.size, chosen.size),
                            fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
                Box {
                    Surface(
                        onClick = { more = true },
                        modifier = Modifier.width(56.dp).height(52.dp),
                        shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 26.dp, bottomEnd = 26.dp),
                        color = cs.primary,
                        contentColor = cs.onPrimary,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(AppIcons.Down, contentDescription = stringResource(R.string.more_save_options), modifier = Modifier.size(22.dp))
                        }
                    }
                    DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.remove_from_all)) },
                            leadingIcon = { Icon(AppIcons.Trash, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            onClick = {
                                more = false
                                vm.bookmarks.removeEverywhere(pos)
                                onDismiss()
                            },
                        )
                    }
                }
            }
        }
    }

    if (naming) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text(stringResource(R.string.new_list)) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, singleLine = true, label = { Text(stringResource(R.string.list_name)) })
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val id = vm.bookmarks.createList(name)
                    chosen = chosen + id
                    naming = false
                }) { Text(stringResource(R.string.create)) }
            },
            dismissButton = { TextButton(onClick = { naming = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ListTile(l: BookmarkList, on: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(104.dp).pressScale(interaction),
        shape = morphShape(interaction, if (on) 28.dp else 12.dp),
        color = if (on) cs.primary else cs.surfaceContainerLowest,
        contentColor = if (on) cs.onPrimary else cs.onSurface,
        interactionSource = interaction,
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            if (on) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Surface(Modifier.size(44.dp), shape = Shapes.Cookie, color = cs.surface) {}
                    Icon(AppIcons.Bookmark, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                }
                Surface(Modifier.align(Alignment.TopEnd).size(24.dp), shape = CircleShape, color = cs.surface) {
                    Box(contentAlignment = Alignment.Center) { Icon(AppIcons.Check, contentDescription = null, tint = cs.primary, modifier = Modifier.size(14.dp)) }
                }
            } else {
                Surface(Modifier.size(44.dp), shape = CircleShape, color = cs.surfaceContainerHigh) {
                    Box(contentAlignment = Alignment.Center) { Icon(AppIcons.Bookmark, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp)) }
                }
                Box(
                    Modifier.align(Alignment.TopEnd).size(24.dp).drawBehind {
                        drawCircle(cs.outline, radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(width = 2.dp.toPx()))
                    },
                )
            }
            Column(Modifier.align(Alignment.BottomStart)) {
                Text(l.name, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    pluralStringResource(R.plurals.ayah_count, l.entries.size, l.entries.size),
                    fontSize = 12.sp, lineHeight = 16.sp,
                    color = if (on) cs.onPrimary.copy(alpha = 0.72f) else cs.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NewListTile(onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val dash: Dp = 2.dp
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(104.dp).drawBehind {
            drawRoundRect(
                color = cs.outline,
                cornerRadius = CornerRadius(12.dp.toPx()),
                style = Stroke(width = dash.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
            )
        },
        shape = RoundedCornerShape(12.dp),
        color = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = cs.onSurface,
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Surface(Modifier.size(44.dp), shape = CircleShape, color = cs.surfaceContainerHigh) {
                Box(contentAlignment = Alignment.Center) { Icon(AppIcons.Plus, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp)) }
            }
            Text(stringResource(R.string.new_list), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.BottomStart))
        }
    }
}
