package io.github.mouadbt.onereaderquran.data

/**
 * Expected fingerprints of the bundled Quran files. They are copied from tools/quran.lock.json,
 * which the "Fetch Quran data" workflow writes when it downloads the files from their sources.
 * CI (tools/verify_quran.py) fails the build if these and the files ever disagree, and the app
 * refuses to show the text if the files on the device do not match them.
 */
object QuranIntegrity {
    /** hafs.tsv: King Fahd Complex text (shown), built from hafsData_v18.json. */
    const val HAFS_SHA256 = "7334324a7bd1ec0d8af73d98767eb87735cfd5dee8b15676c3102c559b931a4f"

    /** quran-uthmani.txt: Tanzil text in standard Unicode (copy and share only). */
    const val TEXT_SHA256 = "7f30c647331a61100ebf24a80507dc0fcdd9f2df97f1312b5b2dfcb982a7f326"

    /** quran-data.xml: Tanzil metadata (surah names). */
    const val META_SHA256 = "8867c1d88191472adec9db694b3cd9f135b1a2ef580574d32cf888dcb22c5c7a"

    const val AYAH_COUNT = 6236
    const val SAJDA_COUNT = 15

    /** Standard ayah counts per surah (Hafs 'an 'Asim, Kufan count). */
    val AYAHS_PER_SURA = intArrayOf(
        7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
        112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85,
        54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13,
        14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42,
        29, 19, 36, 25, 22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11,
        11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6,
    )
}
