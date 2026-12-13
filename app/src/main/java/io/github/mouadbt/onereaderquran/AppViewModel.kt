package io.github.mouadbt.onereaderquran

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.mouadbt.onereaderquran.data.BookmarkStore
import io.github.mouadbt.onereaderquran.data.Pos
import io.github.mouadbt.onereaderquran.data.Prefs
import io.github.mouadbt.onereaderquran.data.Quran
import io.github.mouadbt.onereaderquran.data.QuranParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface LoadState {
    data object Loading : LoadState
    data class Ready(val quran: Quran) : LoadState
    data class Failed(val message: String) : LoadState
}

sealed interface Screen {
    data object Home : Screen
    data class Reader(val target: Pos) : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)
    val bookmarks = BookmarkStore(app, app.getString(R.string.default_list))

    private val _quran = MutableStateFlow<LoadState>(LoadState.Loading)
    val quran: StateFlow<LoadState> = _quran

    var screen by mutableStateOf<Screen>(Screen.Home)
        private set

    /** Debug builds only: an ayah to open once the text is loaded (used for screenshots). */
    var openOnStart: Pos? = null

    init {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                try {
                    val assets = app.assets
                    val hafs = assets.open("quran/hafs.tsv").use { it.readBytes() }
                    val text = assets.open("quran/quran-uthmani.txt").use { it.readBytes() }
                    val meta = assets.open("quran/quran-data.xml").use { it.readBytes() }
                    LoadState.Ready(QuranParser.load(hafs, text, meta))
                } catch (e: Exception) {
                    LoadState.Failed(e.message ?: e.toString())
                }
            }
            _quran.value = loaded
            val p = openOnStart
            if (loaded is LoadState.Ready && p != null && p.sura in 1..114 &&
                p.aya in 1..loaded.quran.sura(p.sura).ayas
            ) {
                screen = Screen.Reader(p)
            }
        }
    }

    fun open(p: Pos) {
        screen = Screen.Reader(p)
    }

    fun home() {
        screen = Screen.Home
    }
}
