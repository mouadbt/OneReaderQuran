package io.github.mouadbt.onereaderquran.data

/**
 * Helpers for search only. The folded form is used to MATCH what the user typed; results are
 * always shown with the original, unchanged ayah text.
 */
object ArabicSearch {

    private fun isMark(c: Char): Boolean {
        val t = Character.getType(c)
        return t == Character.NON_SPACING_MARK.toInt() ||
            t == Character.ENCLOSING_MARK.toInt() ||
            t == Character.FORMAT.toInt() ||
            c == 'ـ' || // tatweel
            c in 'ۖ'..'ۭ' // Quranic annotation signs and small letters
    }

    fun fold(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            if (isMark(c)) continue
            val f = when (c) {
                'ٱ', 'آ', 'أ', 'إ' -> 'ا' // alef forms -> alef
                'ى' -> 'ي' // alef maksura -> ya
                'ة' -> 'ه' // ta marbuta -> ha
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                else -> c
            }
            if (f.isWhitespace()) {
                if (sb.isNotEmpty() && sb[sb.length - 1] != ' ') sb.append(' ')
            } else {
                sb.append(f.lowercaseChar())
            }
        }
        return sb.toString().trim()
    }

    fun hasArabic(s: String): Boolean = s.any { it in '؀'..'ۿ' }

    private val ARABIC_DIGITS = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    /** Ayah numbers in the ornament are written with Arabic-Indic digits, as in the Mushaf. */
    fun arabicDigits(n: Int): String = n.toString().map { ARABIC_DIGITS[it - '0'] }.joinToString("")
}
