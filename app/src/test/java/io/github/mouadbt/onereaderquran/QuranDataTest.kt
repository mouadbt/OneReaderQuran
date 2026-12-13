package io.github.mouadbt.onereaderquran

import io.github.mouadbt.onereaderquran.data.ArabicSearch
import io.github.mouadbt.onereaderquran.data.IntegrityException
import io.github.mouadbt.onereaderquran.data.Pos
import io.github.mouadbt.onereaderquran.data.Quran
import io.github.mouadbt.onereaderquran.data.QuranIntegrity
import io.github.mouadbt.onereaderquran.data.QuranParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/** Checks the bundled Quran text exactly as the app loads it. */
class QuranDataTest {
    private val dir = File("src/main/assets/quran")
    private val text = File(dir, "quran-uthmani.txt").readBytes()
    private val meta = File(dir, "quran-data.xml").readBytes()
    private val quran: Quran = QuranParser.load(text, meta)

    @Test
    fun textMatchesVerifiedFingerprint() {
        assertEquals(QuranIntegrity.TEXT_SHA256, QuranParser.sha256(text))
        assertEquals(QuranIntegrity.META_SHA256, QuranParser.sha256(meta))
    }

    @Test
    fun hasEveryAyahInOrder() {
        assertEquals(6236, quran.ayahs.size)
        assertEquals(114, quran.suras.size)
        var k = 0
        for (s in 1..114) {
            assertEquals(QuranIntegrity.AYAHS_PER_SURA[s - 1], quran.ayahsOf(s).size)
            for (a in 1..QuranIntegrity.AYAHS_PER_SURA[s - 1]) {
                val ay = quran.ayahs[k++]
                assertEquals(s, ay.sura)
                assertEquals(a, ay.aya)
                assertEquals(ay, quran.ayah(s, a))
            }
        }
    }

    @Test
    fun positionsMatchTheMadinahMushaf() {
        assertEquals(1, quran.pageOf(Pos(1, 1)))
        assertEquals(2, quran.pageOf(Pos(2, 1)))
        assertEquals(604, quran.pageOf(Pos(114, 6)))
        assertEquals(2, quran.juzOf(Pos(2, 142)))
        assertEquals(1, quran.juzOf(Pos(2, 141)))
        assertEquals(30, quran.juzOf(Pos(78, 1)))
        assertEquals(60, quran.hizbOf(Pos(114, 6)))
        assertEquals(240, quran.quarterOf(Pos(114, 6)))
    }

    /** The app only ever shows the stored text; ayah 1 may be split at a word boundary for the basmala header. */
    @Test
    fun displayedTextIsTheStoredText() {
        var split = 0
        for (a in quran.ayahs) {
            val body = quran.bodyOf(a)
            if (body != a.text) {
                split++
                assertEquals(1, a.aya)
                assertTrue(a.sura != 1 && a.sura != 9)
                assertEquals(a.text, quran.basmalaHeader(a.sura) + " " + body)
                assertTrue(body.isNotBlank())
            }
        }
        // Tanzil writes the basmala at the start of ayah 1 of all 112 surahs other than 1 and 9.
        assertEquals(112, split)
        assertEquals(quran.ayahs[0].text, quran.basmala)
    }

    @Test
    fun changedTextIsRefused() {
        val bad = text.copyOf()
        val i = bad.size / 2
        bad[i] = (bad[i].toInt() xor 1).toByte()
        try {
            QuranParser.load(bad, meta)
            fail("a changed text must be refused")
        } catch (e: IntegrityException) {
            // expected
        }
    }

    @Test
    fun searchFoldingIgnoresMarks() {
        val a = quran.ayah(1, 2)
        val folded = ArabicSearch.fold(a.text)
        assertTrue(folded.isNotEmpty())
        assertTrue(folded.none { Character.getType(it) == Character.NON_SPACING_MARK.toInt() })
        assertEquals("١٢٣", ArabicSearch.arabicDigits(123))
    }
}
