package dev.kirie.launcher.voice

import java.text.Normalizer

/**
 * Finds the app that a spoken name most likely means. Speech recognition writes an app's name the way
 * it sounds: "What's app", "Spotifai", or in Hindi "व्हाट्सएप". Names are compared by their sound: Hindi
 * script is written out in Latin letters first, then both sides lose their vowels and letters that
 * sound alike become one (ph and f, w and v, z and j...). "व्हाट्सएप" and "WhatsApp" both come to "vtsp".
 */
object SoundAlike {
    /** The app whose name sounds most like [spoken], or null when none is close enough to be sure. */
    fun <T> bestMatch(spoken: String, candidates: List<T>, label: (T) -> String): T? {
        val said = plain(romanise(spoken))
        if (said.isEmpty()) return null
        // The name as written wins outright: "Maps" must not open "Meesho".
        candidates.firstOrNull { plain(label(it)) == said }?.let { return it }
        val saidKey = key(said)
        if (saidKey.length < 2) return null
        var best: T? = null
        var bestScore = Int.MAX_VALUE
        var tie = false
        // One letter off is allowed in longer names, where a wrong letter can't make another app's name.
        val allowed = if (saidKey.length >= 4) 1 else 0
        for (c in candidates) {
            val name = plain(label(c))
            if (name.isEmpty()) continue
            val score = distance(saidKey, key(name))
            if (score > allowed) continue
            if (score < bestScore) {
                best = c
                bestScore = score
                tie = false
            } else if (score == bestScore) {
                tie = true
            }
        }
        // Two apps that sound the same: better to show the results than to open the wrong one.
        if (best != null) return if (tie) null else best
        // The start of a longer name, "Spotify" for "Spotify Music", when only one app starts that way.
        if (saidKey.length < 3) return null
        return candidates.filter { key(plain(label(it))).startsWith(saidKey) }.singleOrNull()
    }

    /** Lower case letters and digits only, with accents dropped: "What's App!" is "whatsapp". */
    internal fun plain(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .filter { it in 'a'..'z' || it in '0'..'9' }

    /**
     * The sound of a Latin name, without its vowels: "whatsapp" is "vtsp", "phonepe" is "fnp".
     * The first letter is kept as a consonant when it is one; y and h after another letter are dropped.
     */
    internal fun key(name: String): String {
        var s = name
        for ((from, to) in DIGRAPHS) s = s.replace(from, to)
        val out = StringBuilder()
        for ((i, raw) in s.withIndex()) {
            val c = SAME[raw] ?: raw
            if (c in VOWELS) continue
            // A w after a vowel is part of the vowel: "show", "how".
            if (raw == 'w' && i > 0 && s[i - 1] in VOWELS) continue
            if ((c == 'h' || c == 'y') && i > 0) continue
            if (out.isNotEmpty() && out.last() == c) continue
            out.append(c)
        }
        return out.toString()
    }

    /** Hindi (Devanagari) written out in Latin letters, the way people type Hindi in chats. */
    fun romanise(text: String): String {
        if (text.none { it in '\u0900'..'\u097F' }) return text
        val out = StringBuilder()
        val s = Normalizer.normalize(text, Normalizer.Form.NFC)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            var consonant = CONSONANTS[c]
            if (consonant != null) {
                // A dot under the letter (nukta) makes another sound: ज़ is z, फ़ is f.
                if (i + 1 < s.length && s[i + 1] == '\u093C') {
                    consonant = NUKTA[c] ?: consonant
                    i++
                }
                out.append(consonant)
                val next = s.getOrNull(i + 1)
                when {
                    next == '\u094D' -> i++ // virama: no vowel after it
                    next != null && next in SIGNS -> {
                        out.append(SIGNS.getValue(next))
                        i++
                    }
                    // The vowel every letter carries, except at the end of a word, where Hindi drops it.
                    next != null && (next in CONSONANTS || next in MARKS) -> out.append('a')
                    else -> Unit
                }
            } else {
                out.append(VOWEL_LETTERS[c] ?: MARKS[c] ?: DIGITS[c] ?: c.toString())
            }
            i++
        }
        return out.toString()
    }

    /** Edit distance, for keys of a few letters. */
    internal fun distance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            prev = cur
        }
        return prev[b.length]
    }

    private const val VOWELS = "aeiou"
    private val DIGRAPHS = listOf("ph" to "f", "ck" to "k", "qu" to "k", "x" to "ks", "sh" to "s", "ch" to "c", "tch" to "c")
    private val SAME = mapOf('w' to 'v', 'q' to 'k', 'z' to 'j', 'c' to 'k')

    private val CONSONANTS = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "n",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "n",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v", 'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
    )
    private val NUKTA = mapOf('क' to "q", 'ख' to "kh", 'ग' to "g", 'ज' to "z", 'ड' to "r", 'ढ' to "rh", 'फ' to "f", 'य' to "y")
    private val SIGNS = mapOf(
        'ा' to "a", 'ि' to "i", 'ी' to "i", 'ु' to "u", 'ू' to "u", 'ृ' to "ri",
        'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au", 'ॉ' to "o", 'ॅ' to "e",
    )
    private val VOWEL_LETTERS = mapOf(
        'अ' to "a", 'आ' to "a", 'इ' to "i", 'ई' to "i", 'उ' to "u", 'ऊ' to "u", 'ऋ' to "ri",
        'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऑ' to "o", 'ऍ' to "e",
    )
    private val MARKS = mapOf('ं' to "n", 'ँ' to "n", 'ः' to "h", '़' to "")
    private val DIGITS = ('०'..'९').mapIndexed { i, c -> c to i.toString() }.toMap()
}
