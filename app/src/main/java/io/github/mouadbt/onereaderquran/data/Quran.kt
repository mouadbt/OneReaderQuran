package io.github.mouadbt.onereaderquran.data

import org.w3c.dom.Element
import java.io.InputStream
import java.security.MessageDigest
import javax.xml.parsers.DocumentBuilderFactory

/** One ayah, exactly as stored in the Tanzil text file. [text] is never changed. */
data class Ayah(val sura: Int, val aya: Int, val text: String)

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

    /** The basmala as written in ayah 1:1 of the source text. Never typed by hand. */
    val basmala: String = ayahs.first().text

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

    private val basmalaLetters = letters(basmala)

    /**
     * In the Tanzil text the first ayah of every surah except 1 and 9 starts with the basmala
     * (its first four words). Returns the index of the space after those words, or -1.
     * A prefix only counts when its letters are exactly the basmala's letters.
     */
    private fun basmalaEnd(a: Ayah): Int {
        if (a.aya != 1 || a.sura == 1 || a.sura == 9) return -1
        var spaces = 0
        for ((i, c) in a.text.withIndex()) {
            if (c == ' ' && ++spaces == 4) {
                return if (letters(a.text.substring(0, i)) == basmalaLetters) i else -1
            }
        }
        return -1
    }

    /**
     * The part of an ayah shown in the text flow. When ayah 1 starts with the basmala, the
     * basmala is shown as a header above the surah instead (like the printed Mushaf), so the text
     * is only split at a word boundary; no character is changed or dropped.
     */
    fun bodyOf(a: Ayah): String {
        val end = basmalaEnd(a)
        return if (end < 0) a.text else a.text.substring(end + 1)
    }

    /** The basmala header for a surah, exactly as written at the start of its first ayah. */
    fun basmalaHeader(sura: Int): String {
        val a = ayah(sura, 1)
        val end = basmalaEnd(a)
        return if (end < 0) basmala else a.text.substring(0, end)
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

    /** 1-based juz number. */
    fun juzOf(p: Pos): Int = lastAtOrBefore(meta.juzs, p) + 1

    /** 1-based hizb number (60 in total). */
    fun hizbOf(p: Pos): Int = lastAtOrBefore(meta.quarters, p) / 4 + 1

    /** 1-based quarter number (240 in total). */
    fun quarterOf(p: Pos): Int = lastAtOrBefore(meta.quarters, p) + 1

    /** 1-based Madinah Mushaf page number (604 in total). */
    fun pageOf(p: Pos): Int = lastAtOrBefore(meta.pages, p) + 1

    fun isSajda(p: Pos): Boolean = meta.sajdas.contains(p)
}

object QuranParser {

    fun parseText(input: InputStream): List<Ayah> {
        val out = ArrayList<Ayah>(6236)
        input.bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (raw in lines) {
                val line = raw.removeSuffix("\r").removePrefix("﻿")
                if (line.isEmpty() || line.startsWith("#")) continue
                val p1 = line.indexOf('|')
                val p2 = line.indexOf('|', p1 + 1)
                require(p1 > 0 && p2 > p1) { "Bad line in Quran text" }
                out += Ayah(line.substring(0, p1).toInt(), line.substring(p1 + 1, p2).toInt(), line.substring(p2 + 1))
            }
        }
        return out
    }

    fun parseMeta(input: InputStream): QuranMeta {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(input)
        fun elements(tag: String): List<Element> {
            val nl = doc.getElementsByTagName(tag)
            return (0 until nl.length).map { nl.item(it) as Element }
        }
        fun Element.int(name: String): Int = getAttribute(name).trim().toInt()
        fun Element.pos(): Pos = Pos(int("sura"), int("aya"))
        val suras = elements("sura").map {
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
        return QuranMeta(
            suras = suras,
            juzs = elements("juz").map { it.pos() },
            quarters = elements("quarter").map { it.pos() },
            pages = elements("page").map { it.pos() },
            sajdas = elements("sajda").map { it.pos() },
        )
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
    fun load(textBytes: ByteArray, metaBytes: ByteArray): Quran {
        if (sha256(textBytes) != QuranIntegrity.TEXT_SHA256) throw IntegrityException("text hash")
        if (sha256(metaBytes) != QuranIntegrity.META_SHA256) throw IntegrityException("metadata hash")
        val ayahs = parseText(textBytes.inputStream())
        val meta = parseMeta(metaBytes.inputStream())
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
                if (ay.sura != i + 1 || ay.aya != a || ay.text.isBlank()) throw IntegrityException("ayah ${i + 1}:$a")
            }
        }
        if (meta.juzs.size != 30 || meta.quarters.size != 240 || meta.pages.size != 604) {
            throw IntegrityException("juz/hizb/page tables")
        }
    }
}

class IntegrityException(what: String) : Exception("Quran data integrity check failed: $what")
