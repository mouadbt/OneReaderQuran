package io.github.mouadbt.onereaderquran.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mouadbt.onereaderquran.AppViewModel
import io.github.mouadbt.onereaderquran.BuildConfigInfo
import io.github.mouadbt.onereaderquran.R
import io.github.mouadbt.onereaderquran.data.Pos
import io.github.mouadbt.onereaderquran.data.Quran
import io.github.mouadbt.onereaderquran.data.Settings
import io.github.mouadbt.onereaderquran.data.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(vm: AppViewModel, quran: Quran, onLanguageChanged: () -> Unit) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val lastRead by vm.prefs.lastRead.collectAsStateWithLifecycle()
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme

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
                SettingsPanel(
                    vm = vm,
                    quran = quran,
                    settings = settings,
                    onLanguageChanged = onLanguageChanged,
                    onClose = { scope.launch { drawer.close() } },
                )
            }
        },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 12.dp, start = 16.dp, end = 16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.quran_title),
                    style = MaterialTheme.typography.displayLarge,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                )
                RoundIconButton(AppIcons.Gear, stringResource(R.string.settings), cs.surfaceContainerHigh, { scope.launch { drawer.open() } })
            }
            BrowsePane(
                vm = vm,
                quran = quran,
                currentSura = lastRead?.sura,
                onOpen = { vm.open(it) },
                modifier = Modifier.weight(1f),
                lastReadCard = lastReadItem(quran, lastRead) { vm.open(it) },
                contentPadding = PaddingValues(bottom = 24.dp),
            )
            Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
        }
    }
}

private fun lastReadItem(quran: Quran, p: Pos?, open: (Pos) -> Unit): (LazyListScope.() -> Unit)? {
    if (p == null) return null
    return { item(key = "last") { LastReadCard(quran, p) { open(p) } } }
}

@Composable
private fun SettingsPanel(
    vm: AppViewModel,
    quran: Quran,
    settings: Settings,
    onLanguageChanged: () -> Unit,
    onClose: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var about by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.displaySmall, color = cs.onSurface, modifier = Modifier.weight(1f))
            RoundIconButton(AppIcons.Close, stringResource(R.string.close), cs.surfaceContainerHigh, onClose)
        }

        val langs = listOf("en", "ar", "fr")
        Labeled(stringResource(R.string.language)) {
            ConnectedGroup(
                options = listOf("English", "العربية", "Français"),
                selected = langs.indexOf(settings.language.ifEmpty { currentLanguage() }).coerceAtLeast(0),
                onSelect = { i ->
                    if (langs[i] != settings.language) {
                        vm.prefs.update { it.copy(language = langs[i]) }
                        onLanguageChanged()
                    }
                },
                textStyle = { i -> if (i == 1) TextStyle(fontFamily = ArabicFont, fontSize = 17.sp) else TextStyle(fontSize = 14.sp) },
            )
        }

        Labeled(stringResource(R.string.theme)) {
            ConnectedGroup(
                options = listOf(stringResource(R.string.theme_light), stringResource(R.string.theme_dark), stringResource(R.string.theme_system)),
                selected = settings.theme.ordinal,
                onSelect = { i -> vm.prefs.update { it.copy(theme = ThemeMode.entries[i]) } },
            )
        }

        val dynamicOk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        SwitchRow(
            label = stringResource(R.string.device_colors),
            sub = stringResource(if (dynamicOk) R.string.device_colors_sub else R.string.device_colors_unavailable),
            checked = settings.deviceColors && dynamicOk,
            enabled = dynamicOk,
            shape = RoundedCornerShape(16.dp),
            onChange = { on -> vm.prefs.update { it.copy(deviceColors = on) } },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Labeled(stringResource(R.string.quran_script), Modifier.weight(1f)) {
                ConnectedGroup(
                    options = listOf(stringResource(R.string.uthmani), stringResource(R.string.indopak)),
                    selected = 0,
                    onSelect = {},
                    enabled = { it == 0 },
                )
            }
            Labeled(stringResource(R.string.riwayah), Modifier.weight(1f)) {
                ConnectedGroup(
                    options = listOf(stringResource(R.string.hafs), stringResource(R.string.warsh)),
                    selected = 0,
                    onSelect = {},
                    enabled = { it == 0 },
                )
            }
        }
        Text(stringResource(R.string.coming_later), fontSize = 12.sp, lineHeight = 16.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))

        TextSizeControl(quran, settings.textSize) { v -> vm.prefs.update { it.copy(textSize = v) } }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SwitchRow(
                label = stringResource(R.string.keep_screen_on),
                sub = stringResource(R.string.while_reading),
                checked = settings.keepScreenOn,
                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 4.dp),
                onChange = { on -> vm.prefs.update { it.copy(keepScreenOn = on) } },
            )
            SwitchRow(
                label = stringResource(R.string.hide_bar),
                sub = stringResource(R.string.hide_bar_sub),
                checked = settings.hideBarOnScroll,
                shape = RoundedCornerShape(4.dp, 4.dp, 16.dp, 16.dp),
                onChange = { on -> vm.prefs.update { it.copy(hideBarOnScroll = on) } },
            )
        }

        val interaction = remember { MutableInteractionSource() }
        Surface(
            onClick = { about = true },
            modifier = Modifier.fillMaxWidth().height(56.dp).pressScale(interaction),
            shape = morphShape(interaction, 16.dp),
            color = cs.surfaceContainerLow,
            interactionSource = interaction,
        ) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(AppIcons.Info, contentDescription = null, modifier = Modifier.size(22.dp))
                Text(stringResource(R.string.about), fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
    if (about) AboutDialog { about = false }
}

@Composable
private fun currentLanguage(): String {
    val l = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    return if (l in listOf("en", "ar", "fr")) l else "en"
}

@Composable
private fun Labeled(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
        content()
    }
}

@Composable
fun SwitchRow(
    label: String,
    sub: String,
    checked: Boolean,
    shape: RoundedCornerShape,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = { onChange(!checked) },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(64.dp).semantics { role = Role.Switch },
        shape = shape,
        color = cs.surfaceContainerLow,
        interactionSource = interaction,
    ) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, color = if (enabled) cs.onSurface else cs.onSurface.copy(alpha = 0.38f))
                Text(sub, fontSize = 12.sp, lineHeight = 16.sp, color = cs.onSurfaceVariant)
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                thumbContent = if (checked) {
                    { Icon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
                } else null,
            )
        }
    }
}

/** Text size slider with a basmala preview (taken from ayah 1:1 of the verified text). */
@Composable
fun TextSizeControl(quran: Quran, size: Int, onChange: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text(stringResource(R.string.text_size), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(size.toString(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
        }
        Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    quran.basmala,
                    fontFamily = QuranFont,
                    fontSize = size.sp,
                    lineHeight = (size * 1.9f).sp,
                    textAlign = TextAlign.Center,
                    style = TextStyle(textDirection = TextDirection.Rtl),
                    color = cs.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("A", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant)
                    Slider(
                        value = size.toFloat(),
                        onValueChange = { onChange(it.toInt()) },
                        valueRange = MIN_TEXT.toFloat()..MAX_TEXT.toFloat(),
                        steps = MAX_TEXT - MIN_TEXT - 1,
                        modifier = Modifier.weight(1f).semantics { stateDescription = size.toString() },
                    )
                    Text("A", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}

const val MIN_TEXT = 16
const val MAX_TEXT = 40

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.about)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.about_text))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for ((label, url) in listOf(
                        R.string.open_kfgqpc to "https://qurancomplex.gov.sa/en/techquran/dev/",
                        R.string.open_tanzil to "https://tanzil.net",
                    )) {
                        TextButton(onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        }) { Text(stringResource(label)) }
                    }
                }
                Text(stringResource(R.string.version, BuildConfigInfo.versionName(context)), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
