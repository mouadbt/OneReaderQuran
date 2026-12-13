package io.github.mouadbt.onereaderquran.data

import org.w3c.dom.Element
import java.io.InputStream
import java.security.MessageDigest
import javax.xml.parsers.DocumentBuilderFactory

/**
 * One ayah. None of the three texts is ever changed.
 *
 * [text] is the King Fahd Glorious Qur'an Printing Complex (KFGQPC) Hafs text, exactly as in
 * hafs.tsv. It may begin with ۞ (start of a hizb quarter) and ends with a no-break space and the
 * ayah's number, which the King Fahd font draws as the ayah-end sign. It is only shown in that font.
 *
 * [simple] is the same file's plain spelling without marks. It is used only for search.
 *
 * [standard] is the Tanzil Uthmani text in standard Unicode. It is used only when the user copies or
 * shares an ayah, because other apps cannot draw the King Fahd encoding. In ayah 1 of every surah
 * except 1 and 9 it starts with the basmala.
 */
data class Ayah(val sura: Int, val aya: Int, val text: String, val simple: String, val standard: String)

data class Pos(val sura: Int, val aya: Int) : Comparable<Pos> {
    override fun compareTo(other: Pos): Int =
        if (sura != other.sura) sura.compareTo(other.sura) else aya.compareTo(other.aya)
}

data class Sura(
    val index: Int,
    val ayas: Int,
    /** 0-based offset of the surah's first ayah in the whole text. */
    val start: Int,
    val name: String,
    val tname: String,
    val ename: String,
    val type: String,
    val order: Int,
) {
    val isMeccan: Boolean get() = type.equals("Meccan", ignoreCase = true)
}

class QuranMeta(
    val suras: List<Sura>,
    val juzs: List<Pos>,
    val quarters: List<Pos>,
    val pages: List<Pos>,
    val sajdas: List<Pos>,
)

class Quran(val ayahs: List<Ayah>, val meta: QuranMeta) {

    val suras: List<Sura> get() = meta.suras

    /**
     * The basmala header, in the King Fahd text: ayah 1:1 without its number. Never typed by hand.
     * Shown above every surah except 1 (where it is ayah 1) and 9.
     */
    val basmala: String = ayahs.first().text.substringBeforeLast(NBSP)

    fun sura(index: Int): Sura = meta.suras[index - 1]

    fun indexOf(sura: Int, aya: Int): Int = meta.suras[sura - 1].start + aya - 1

    fun ayah(sura: Int, aya: Int): Ayah = ayahs[indexOf(sura, aya)]

    fun ayahsOf(sura: Int): List<Ayah> {
        val s = meta.suras[sura - 1]
        return ayahs.subList(s.start, s.start + s.ayas)
    }

    private fun letters(s: String): String = buildString {
        for (c in s) {
            if (c == ' ' || c == '\u0640' || Character.getType(c) == Character.NON_SPACING_MARK.toInt()) continue
            append(c)
        }
    }

    private val standardBasmalaLetters = letters(ayahs.first().standard)

    /**
     * In the Tanzil text the first ayah of every surah except 1 and 9 starts with the basmala
     * (its first four words). Returns the index of the space after those words, or -1.
     * A prefix only counts when its letters are exactly the basmala's letters.
     */
    private fun standardBasmalaEnd(a: Ayah): Int {
        if (a.aya != 1 || a.sura == 1 || a.sura == 9) return -1
        var spaces = 0
        for ((i, c) in a.standard.withIndex()) {
            if (c == ' ' && ++spaces == 4) {
                return if (letters(a.standard.substring(0, i)) == standardBasmalaLetters) i else -1
            }
        }
        return -1
    }

    /**
     * The ayah in standard Unicode (Tanzil), for copying and sharing. The basmala that Tanzil writes
     * at the start of ayah 1 is left out, as it is not part of the ayah (the King Fahd text does the
     * same). The text is only split at a word boundary; no character is changed.
     */
    fun copyText(a: Ayah): String {
        val end = standardBasmalaEnd(a)
        return if (end < 0) a.standard else a.standard.substring(end + 1)
    }

    /** True when a basmala header is shown above this surah. */
    fun hasBasmalaHeader(sura: Int): Boolean = sura != 1 && sura != 9

    private fun lastAtOrBefore(list: List<Pos>, p: Pos): Int {
        var lo = 0
        var hi = list.size - 1
        var ans = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (list[mid] <= p) {
                ans = mid; lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    /** 1-based juz number. Juz k starts with hizb quarter 8k-7, where the Mushaf prints its juz mark. */
    fun juzOf(p: Pos): Int = lastAtOrBefore(meta.juzs, p) + 1

    /** 1-based hizb number (60 in total). */
    fun hizbOf(p: Pos): Int = lastAtOrBefore(meta.quarters, p) / 4 + 1

    /** 1-based quarter number (240 in total). */
    fun quarterOf(p: Pos): Int = lastAtOrBefore(meta.quarters, p) + 1

    /** 1-based Madinah Mushaf page number (604 in total). */
    fun pageOf(p: Pos): Int = lastAtOrBefore(meta.pages, p) + 1

    fun isSajda(p: Pos): Boolean = meta.sajdas.contains(p)
}

private const val NBSP = '\u00A0'

/** One line of hafs.tsv. */
class HafsRow(val sura: Int, val aya: Int, val page: Int, val quarter: Int, val text: String, val simple: String)

object QuranParser {

    /** Tanzil text file: one "sura|aya|text" line per ayah. */
    fun parseText(input: InputStream): List<Ayah> {
        val out = ArrayList<Ayah>(6236)
        input.bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (raw in lines) {
                val line = raw.removeSuffix("\r").removePrefix("\uFEFF")
                if (line.isEmpty() || line.startsWith("#")) continue
                val p1 = line.indexOf('|')
                val p2 = line.indexOf('|', p1 + 1)
                require(p1 > 0 && p2 > p1) { "Bad line in Quran text" }
                val text = line.substring(p2 + 1)
                out += Ayah(line.substring(0, p1).toInt(), line.substring(p1 + 1, p2).toInt(), text, "", text)
            }
        }
        return out
    }

    /** hafs.tsv: "sura, aya, page, quarter, text, simple", tab separated, "#" lines are comments. */
    fun parseHafs(input: InputStream): List<HafsRow> {
        val out = ArrayList<HafsRow>(6236)
        input.bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (line in lines) {
                if (line.isEmpty() || line.startsWith("#")) continue
                val f = line.split('\t')
                if (f.size != 6) throw IntegrityException("bad line in hafs.tsv")
                out += HafsRow(f[0].toInt(), f[1].toInt(), f[2].toInt(), f[3].toInt(), f[4], f[5])
            }
        }
        return out
    }

    /** Surah list from Tanzil's quran-data.xml (names, ayah counts, Meccan/Medinan). */
    fun parseSuras(input: InputStream): List<Sura> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(input)
        fun elements(tag: String): List<Element> {
            val nl = doc.getElementsByTagName(tag)
            return (0 until nl.length).map { nl.item(it) as Element }
        }
        fun Element.int(name: String): Int = getAttribute(name).trim().toInt()
        return elements("sura").map {
            Sura(
                index = it.int("index"),
                ayas = it.int("ayas"),
                start = it.int("start"),
                name = it.getAttribute("name"),
                tname = it.getAttribute("tname"),
                ename = it.getAttribute("ename"),
                type = it.getAttribute("type"),
                order = it.getAttribute("order").toIntOrNull() ?: 0,
            )
        }
    }

    /**
     * Pages, hizb quarters, juz and sajdahs from the King Fahd file; surah names from Tanzil.
     * Checks that every row is the expected ayah and that the numbering only ever steps by one.
     */
    fun buildMeta(rows: List<HafsRow>, suras: List<Sura>): QuranMeta {
        val pages = ArrayList<Pos>(604)
        val quarters = ArrayList<Pos>(240)
        val sajdas = ArrayList<Pos>()
        for (r in rows) {
            val p = Pos(r.sura, r.aya)
            if (r.page == pages.size + 1) pages += p else if (r.page != pages.size) throw IntegrityException("page at $p")
            if (r.quarter == quarters.size + 1) quarters += p else if (r.quarter != quarters.size) {
                throw IntegrityException("hizb quarter at $p")
            }
            if (r.text.contains('\u06E9')) sajdas += p
        }
        val juzs = quarters.filterIndexed { i, _ -> i % 8 == 0 }
        return QuranMeta(suras = suras, juzs = juzs, quarters = quarters, pages = pages, sajdas = sajdas)
    }

    fun sha256(bytes: ByteArray): String {
        val hex = "0123456789abcdef"
        val sb = StringBuilder(64)
        for (b in MessageDigest.getInstance("SHA-256").digest(bytes)) {
            val v = b.toInt() and 0xFF
            sb.append(hex[v ushr 4]).append(hex[v and 0x0F])
        }
        return sb.toString()
    }

    /**
     * Loads and checks the text. Throws [IntegrityException] if anything is off, so the app never
     * shows a text that differs from the verified download.
     */
    fun load(hafsBytes: ByteArray, standardBytes: ByteArray, metaBytes: ByteArray): Quran {
        if (sha256(hafsBytes) != QuranIntegrity.HAFS_SHA256) throw IntegrityException("text hash")
        if (sha256(standardBytes) != QuranIntegrity.TEXT_SHA256) throw IntegrityException("standard text hash")
        if (sha256(metaBytes) != QuranIntegrity.META_SHA256) throw IntegrityException("metadata hash")
        val rows = parseHafs(hafsBytes.inputStream())
        val standard = parseText(standardBytes.inputStream())
        if (rows.size != QuranIntegrity.AYAH_COUNT || standard.size != QuranIntegrity.AYAH_COUNT) {
            throw IntegrityException("ayah count ${rows.size}/${standard.size}")
        }
        val ayahs = rows.mapIndexed { i, r ->
            val t = standard[i]
            if (t.sura != r.sura || t.aya != r.aya) throw IntegrityException("ayah ${r.sura}:${r.aya}")
            Ayah(r.sura, r.aya, r.text, r.simple, t.standard)
        }
        val meta = buildMeta(rows, parseSuras(metaBytes.inputStream()))
        check(ayahs, meta)
        return Quran(ayahs, meta)
    }

    fun check(ayahs: List<Ayah>, meta: QuranMeta) {
        if (ayahs.size != QuranIntegrity.AYAH_COUNT) throw IntegrityException("ayah count ${ayahs.size}")
        if (meta.suras.size != 114) throw IntegrityException("surah count")
        var k = 0
        for ((i, s) in meta.suras.withIndex()) {
            if (s.index != i + 1 || s.ayas != QuranIntegrity.AYAHS_PER_SURA[i] || s.start != k) {
                throw IntegrityException("surah ${i + 1}")
            }
            for (a in 1..s.ayas) {
                val ay = ayahs[k++]
                if (ay.sura != i + 1 || ay.aya != a || ay.text.isBlank() || ay.simple.isBlank() || ay.standard.isBlank() ||
                    !ay.text.endsWith("$NBSP" + ArabicSearch.arabicDigits(a))
                ) {
                    throw IntegrityException("ayah ${i + 1}:$a")
                }
            }
        }
        if (meta.juzs.size != 30 || meta.quarters.size != 240 || meta.pages.size != 604 ||
            meta.sajdas.size != QuranIntegrity.SAJDA_COUNT
        ) {
            throw IntegrityException("juz/hizb/page/sajdah tables")
        }
    }
}

class IntegrityException(what: String) : Exception("Quran data integrity check failed: $what")
