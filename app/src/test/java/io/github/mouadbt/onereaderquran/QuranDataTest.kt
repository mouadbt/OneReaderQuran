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
    private val hafs = File(dir, "hafs.tsv").readBytes()
    private val text = File(dir, "quran-uthmani.txt").readBytes()
    private val meta = File(dir, "quran-data.xml").readBytes()
    private val quran: Quran = QuranParser.load(hafs, text, meta)

    @Test
    fun textMatchesVerifiedFingerprint() {
        assertEquals(QuranIntegrity.HAFS_SHA256, QuranParser.sha256(hafs))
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
        assertEquals(1, quran.juzOf(Pos(2, 141)))
        assertEquals(2, quran.juzOf(Pos(2, 142)))
        // Juz 4 and 11 start where the Mushaf prints their ۞ juz mark.
        assertEquals(3, quran.juzOf(Pos(3, 92)))
        assertEquals(4, quran.juzOf(Pos(3, 93)))
        assertEquals(10, quran.juzOf(Pos(9, 92)))
        assertEquals(11, quran.juzOf(Pos(9, 93)))
        assertEquals(30, quran.juzOf(Pos(78, 1)))
        assertEquals(60, quran.hizbOf(Pos(114, 6)))
        assertEquals(240, quran.quarterOf(Pos(114, 6)))
        assertEquals(
            listOf(
                Pos(7, 206), Pos(13, 15), Pos(16, 50), Pos(17, 109), Pos(19, 58), Pos(22, 18), Pos(22, 77),
                Pos(25, 60), Pos(27, 26), Pos(32, 15), Pos(38, 24), Pos(41, 38), Pos(53, 62), Pos(84, 21), Pos(96, 19),
            ),
            quran.meta.sajdas,
        )
    }

    /** The reader shows the King Fahd text exactly as stored, each ayah ending with its own number. */
    @Test
    fun shownTextIsTheStoredText() {
        val rows = QuranParser.parseHafs(hafs.inputStream())
        assertEquals(6236, rows.size)
        for ((i, a) in quran.ayahs.withIndex()) {
            assertEquals(rows[i].text, a.text)
            assertTrue(a.text.endsWith(" " + ArabicSearch.arabicDigits(a.aya)))
        }
        // The basmala header is ayah 1:1 without its number; no other ayah starts with it.
        assertEquals(quran.ayahs[0].text, quran.basmala + " ١")
        assertTrue(quran.ayahs.drop(1).none { it.text.startsWith(quran.basmala) })
    }

    /** Copy and share use the Tanzil standard-Unicode text, only without the basmala prefix of ayah 1. */
    @Test
    fun copiedTextIsTheStandardText() {
        var split = 0
        for (a in quran.ayahs) {
            val c = quran.copyText(a)
            if (c != a.standard) {
                split++
                assertEquals(1, a.aya)
                assertTrue(a.sura != 1 && a.sura != 9)
                assertTrue(c.isNotBlank())
                assertTrue(a.standard.endsWith(" $c"))
            }
        }
        assertEquals(112, split)
    }

    @Test
    fun changedTextIsRefused() {
        fun flip(b: ByteArray) = b.copyOf().also { it[it.size / 2] = (it[it.size / 2].toInt() xor 1).toByte() }
        for ((h, t) in listOf(flip(hafs) to text, hafs to flip(text))) {
            try {
                QuranParser.load(h, t, meta)
                fail("a changed text must be refused")
            } catch (e: IntegrityException) {
                // expected
            }
        }
    }

    @Test
    fun searchFoldingIgnoresMarks() {
        val a = quran.ayah(1, 2)
        val folded = ArabicSearch.fold(a.text)
        assertTrue(folded.isNotEmpty())
        assertTrue(folded.none { Character.getType(it) == Character.NON_SPACING_MARK.toInt() })
        assertTrue(ArabicSearch.fold(a.simple).contains(ArabicSearch.fold("الحمد لله")))
        assertTrue(ArabicSearch.fold(quran.ayah(1, 3).simple).contains(ArabicSearch.fold("الرَّحْمَٰن")))
        assertEquals("١٢٣", ArabicSearch.arabicDigits(123))
    }
}
