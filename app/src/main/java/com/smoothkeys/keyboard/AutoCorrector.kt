package com.smoothkeys.keyboard

import android.content.Context

/**
 * Offline na spelling correction (English + Tagalog/Filipino, ~49k na salita sa assets/words.txt,
 * nakaayos mula pinakakaraniwan). Konserbatibo: 1 letra lang ang pagitan, at hindi ginagalaw ang
 * mga salitang kilala na (kasama ang Tagalog at chat slang sa assets/known.txt). Kapag binura mo agad ang correction, natututo ito at hindi na uulitin.
 */
class AutoCorrector(private val context: Context) {

    @Volatile
    private var rank: HashMap<String, Int>? = null
    private val learned = HashSet<String>()
    @Volatile
    private var known: HashSet<String> = HashSet()
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        learned.addAll(prefs.getStringSet(PREF_LEARNED, emptySet()) ?: emptySet())
        Thread {
            try {
                val map = HashMap<String, Int>(70000)
                context.assets.open("words.txt").bufferedReader().useLines { lines ->
                    var i = 0
                    for (line in lines) {
                        if (line.isNotEmpty()) map[line] = i++
                    }
                }
                val k = HashSet<String>(25000)
                context.assets.open("known.txt").bufferedReader().useLines { lines ->
                    for (line in lines) if (line.isNotEmpty()) k.add(line)
                }
                known = k
                rank = map
            } catch (_: Exception) {
                // walang dictionary: hindi mag-aautocorrect, pero gagana pa rin ang keyboard
            }
        }.start()
    }

    fun learn(word: String) {
        learned.add(word.lowercase())
        prefs.edit().putStringSet(PREF_LEARNED, HashSet(learned)).apply()
    }

    /** Ibabalik ang tamang salita, o null kung walang dapat baguhin. */
    fun correct(word: String): String? {
        val r = rank ?: return null
        val lower = word.lowercase()
        val n = lower.length
        if (n < 3 || n > 20) return null
        if (lower in learned || lower in known) return null
        for (ch in lower) if (!ch.isLetter() && ch != '\'') return null
        if (word.all { it.isUpperCase() }) return null            // acronym, hal. "OMG"
        if (word.drop(1).any { it.isUpperCase() }) return null    // "iPhone", "McDo"

        val own = r[lower]
        if (own != null && own < SUSPECT_RANK) return null        // kilalang salita

        var best: String? = null
        var bestRank = Int.MAX_VALUE
        fun consider(c: String) {
            if (c == lower) return
            val rk = r[c] ?: return
            if (rk < bestRank) {
                best = c
                bestRank = rk
            }
        }

        val sb = StringBuilder(n + 1)
        // burahin ang isang letra
        for (i in 0 until n) {
            sb.setLength(0)
            sb.append(lower, 0, i).append(lower, i + 1, n)
            consider(sb.toString())
        }
        // magpalit ng dalawang magkatabing letra
        for (i in 0 until n - 1) {
            sb.setLength(0)
            sb.append(lower)
            val t = sb[i]
            sb.setCharAt(i, sb[i + 1])
            sb.setCharAt(i + 1, t)
            consider(sb.toString())
        }
        // palitan ang isang letra
        for (i in 0 until n) {
            for (ch in ALPHABET) {
                if (ch == lower[i]) continue
                sb.setLength(0)
                sb.append(lower)
                sb.setCharAt(i, ch)
                consider(sb.toString())
            }
        }
        // dagdagan ng isang letra
        for (i in 0..n) {
            for (ch in ALPHABET) {
                sb.setLength(0)
                sb.append(lower, 0, i).append(ch).append(lower, i, n)
                consider(sb.toString())
            }
        }

        val b = best ?: return null
        if (n == 3 && bestRank > 5000) return null                 // maiikling salita: sobrang karaniwan lang
        if (own != null && bestRank >= GOOD_CANDIDATE_RANK) return null  // kahina-hinalang salita pero walang matinong kapalit
        return if (word[0].isUpperCase()) b.replaceFirstChar { it.uppercase() } else b
    }

    private companion object {
        const val ALPHABET = "abcdefghijklmnopqrstuvwxyz'"
        const val SUSPECT_RANK = 30000          // lampas dito, posibleng typo na nasa listahan (hal. "recieve")
        const val GOOD_CANDIDATE_RANK = 15000
    }
}
