package dadi.core

private val CONSONANTS = "क:k ख:kh ग:g घ:gh ङ:n च:ch छ:chh ज:j झ:jh ञ:n ट:t ठ:th ड:d ढ:dh ण:n त:t थ:th द:d ध:dh न:n प:p फ:ph ब:b भ:bh म:m य:y र:r ल:l व:v श:sh ष:sh स:s ह:h ळ:l"
    .split(' ').associate { it[0] to it.substring(2) }
private val VOWELS = "अ:a आ:a इ:i ई:i उ:u ऊ:u ऋ:ri ए:e ऐ:ai ओ:o औ:au ऑ:o".split(' ').associate { it[0] to it.substring(2) }
private val MATRAS = "ा:a ि:i ी:i ु:u ू:u ृ:ri े:e ै:ai ो:o ौ:au ॉ:o".split(' ').associate { it[0] to it.substring(2) }

/** A Devanagari name as plain letters, good enough to find a file by: सीता देवी becomes "sita devi". */
fun latin(text: String): String {
    val t = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD).replace("\u093c", "")
    val out = StringBuilder()
    var bare = false // a consonant still waiting for its vowel
    var letters = 0 // in this word
    fun close(end: Boolean) { if (bare && !(end && letters > 1)) out.append('a'); bare = false }
    for (c in t) {
        when {
            c in CONSONANTS -> { close(false); out.append(CONSONANTS[c]); bare = true; letters++ }
            c in MATRAS -> { bare = false; out.append(MATRAS[c]) }
            c == '\u094d' -> bare = false
            c == '\u0902' || c == '\u0901' -> { close(false); out.append('n') }
            c in VOWELS -> { close(false); out.append(VOWELS[c]); letters++ }
            else -> { close(true); out.append(c); if (c == ' ') letters = 0 }
        }
    }
    close(true)
    return out.toString()
}
