package dadi.core

import java.util.Base64

/** The type, put into the page itself: a page opened from a disk may not read other files. */
class PageFonts(val tiro: ByteArray, val olChiki: ByteArray? = null)

private val DYES = listOf("#a83a2c", "#27466b", "#8f5a08", "#3f6146")
private val CLOTH = listOf("#f1e4cb", "#e9dcc6", "#f3e8d6", "#e6dfc9")

private fun esc(s: String) = buildString {
    for (c in s) when (c) { '&' -> append("&amp;"); '<' -> append("&lt;"); '>' -> append("&gt;"); '"' -> append("&quot;"); '\'' -> append("&#39;"); else -> append(c) }
}

private val MONTHS_HI = listOf("जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई", "अगस्त", "सितंबर", "अक्तूबर", "नवंबर", "दिसंबर")
private val MONTHS_EN = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

/** "2026-11-14" as people say it: "14 नवंबर 2026". What is not a date stays as it was written. */
fun sayDate(iso: String, hindi: Boolean): String {
    val (year, month, day) = Regex("(\\d{4})-(\\d\\d)-(\\d\\d)").matchEntire(iso)?.destructured ?: return iso
    val name = (if (hindi) MONTHS_HI else MONTHS_EN).getOrNull(month.toInt() - 1) ?: return iso
    return "${day.toInt()} $name $year"
}

/** Both languages, for the page and the book. */
fun sayDateBoth(iso: String) = sayDate(iso, true).let { if (it == iso) iso else "$it (${sayDate(iso, false)})" }

fun clock(ms: Long): String = "%d:%02d".format(java.util.Locale.ROOT, ms / 60000, ms / 1000 % 60)

/** Each speaker has one thread and one cloth, given out in the order they first appear. */
fun dyeOf(c: Quilt, person: String): Int {
    val order = c.stories.sortedWith(compareBy({ it.told }, { it.number }, { it.id })).map { it.person }.distinct()
    val i = order.indexOf(person)
    return if (i < 0) c.people.map { it.id }.sorted().indexOf(person).coerceAtLeast(0) % 4 else i % 4
}

/** The stitches as two paths' worth of SVG, `per` to a row, 34 high. */
fun stitchPath(heights: FloatArray, per: Int): String = buildString {
    heights.forEachIndexed { i, v ->
        val x = 8 + (i % per) * 6
        val y = 18 + i / per * 34
        val h = Math.round(v * 130) / 10.0
        if (h < 1.2) append("M$x ${y}h3.4") else append("M$x ${Math.round((y + h) * 10) / 10.0}L${x + 3} ${Math.round((y - h) * 10) / 10.0}")
    }
}

/** A knot in the thread where each mark is. */
private fun knots(s: Story, stitches: Int): String = s.marks.joinToString("") { m ->
    val i = Stitches.knot(m.ms, s.ms, stitches)
    "<circle class=\"knot\" cx=\"${8 + (i % PER) * 6 + 1}\" cy=\"${18 + i / PER * 34}\" r=\"4.5\"/>"
}

private const val PER = 48
/** However long the story, its patch stays this small and its player in reach. */
private const val ROWS = 6

private fun patch(c: Quilt, s: Story): String = buildString {
    val person = c.person(s.person)
    val dye = dyeOf(c, s.person)
    val file = audioName(c, s)
    val anchor = if (s.consent) "a-${s.id}" else "${s.number}"
    val levels = Stitches.decode(s.stitches)
    val heights = Stitches.fit(Stitches.heights(levels), PER * ROWS)
    val rows = maxOf(1, (heights.size + PER - 1) / PER)
    append("<article class=\"patch\" id=\"$anchor\" style=\"--cloth:${CLOTH[dye]};--dye:${DYES[dye]}\">")
    append("<p class=\"n\">${if (s.consent) "0" else "${s.number}"}</p>")
    val hi = if (s.consent) "पहले पूछा" else s.questionHi.ifEmpty { "उन्होंने बस बोलना शुरू किया" }
    val en = if (s.consent) "First, we asked" else s.questionEn.ifEmpty { "They just began to talk" }
    append("<h3><span lang=\"hi\">${esc(hi)}</span><span class=\"en\" lang=\"en\">${esc(en)}</span></h3>")
    val who = listOf(person?.name.orEmpty(), person?.language.orEmpty(), sayDateBoth(s.told), clock(s.ms), if (s.was.isEmpty()) "" else "was ${s.was}").filter { it.isNotEmpty() }
    append("<p class=\"who\">${who.joinToString(" · ", transform = ::esc)}</p>")
    s.photo?.let { append("<img src=\"photos/$it\" alt=\"${esc("फ़ोटो · photo: ${s.number}")}\" loading=\"lazy\">") }
    append("<audio controls preload=\"none\" src=\"$file\" aria-label=\"${esc("${if (s.consent) 0 else s.number}. ${person?.name.orEmpty()}: $hi")}\"></audio>")
    append("<p class=\"file\"><a href=\"$file\">$file</a></p>")
    if (levels.isNotEmpty()) {
        val d = stitchPath(heights, PER)
        append("<div class=\"cloth\"><svg viewBox=\"0 0 ${PER * 6 + 12} ${rows * 34}\" data-n=\"${heights.size}\" data-per=\"$PER\" aria-hidden=\"true\" focusable=\"false\"><path class=\"chalk\" d=\"$d\"/><path class=\"thread\" d=\"$d\"/>${knots(s, heights.size)}</svg></div>")
    }
    if (s.marks.isNotEmpty()) {
        append("<ul class=\"marks\">")
        for (m in s.marks) append("<li><a href=\"$file#t=${m.ms / 1000}\" data-t=\"${m.ms / 1000.0}\">${clock(m.ms)} ${esc(m.label.ifEmpty { "निशान · mark" })}</a></li>")
        append("</ul>")
    }
    if (s.words.isNotEmpty()) append("<p class=\"words\">${esc(s.words)}</p>")
    for (w in s.also) append("<p class=\"words also\">${esc(w)}</p>")
    append("</article>")
}

private fun leaves(c: Quilt, b: Branch): String = buildString {
    append("<li><span class=\"couple\">")
    for (p in b.people) {
        val voice = c.voiceOf(p.id)
        val years = listOfNotNull(p.born?.toString(), p.gone?.toString()).joinToString(" – ")
        val small = listOf(p.call, years).filter { it.isNotEmpty() }.joinToString(" · ")
        val inner = "<b>${esc(p.name)}</b>" + if (small.isEmpty()) "" else "<small>${esc(small)}</small>"
        if (voice == null) append("<span class=\"hear still\">$inner</span>")
        else {
            val anchor = if (voice.consent) "a-${voice.id}" else "${voice.number}"
            append("<a class=\"hear\" href=\"#$anchor\" data-story=\"$anchor\">$inner<small>सुनिए · listen</small></a>")
        }
    }
    append("</span>")
    if (b.children.isNotEmpty()) append("<ul>${b.children.joinToString("") { leaves(c, it) }}</ul>")
    append("</li>")
}

fun title(c: Quilt): Pair<String, String> =
    if (c.name.isBlank()) "हमारी कहानियाँ" to "Our stories" else "${c.name} की कहानियाँ" to "The stories of ${c.name}"

/** The whole collection as one page. It is complete without its script; the script only sews and jumps. */
fun page(c: Quilt, fonts: PageFonts): String {
    val b64 = Base64.getEncoder()
    val (hi, en) = title(c)
    val stories = c.stories.sortedWith(compareBy({ it.told }, { it.number }, { it.id }))
    val olChiki = fonts.olChiki?.takeIf { _ -> (c.json()).any { it in '\u1c50'..'\u1c7f' } }
    val face = "@font-face{font-family:T;src:url(data:font/ttf;base64,${b64.encodeToString(fonts.tiro)})}" +
        (olChiki?.let { "@font-face{font-family:T;src:url(data:font/ttf;base64,${b64.encodeToString(it)});unicode-range:U+1C50-1C7F}" } ?: "")
    return buildString {
        append("<!doctype html>\n<html lang=\"hi\">\n<head>\n<meta charset=\"utf-8\">\n<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">\n<title>${esc(hi)}</title>\n<style>\n")
        append(face).append(CSS)
        append("</style>\n</head>\n<body>\n<header><h1>${esc(hi)}</h1><p class=\"en\" lang=\"en\">${esc(en)}</p>")
        append("<p>यह पन्ना और आवाज़ें इसी फ़ोल्डर में हैं। किसी ऐप या इंटरनेट की ज़रूरत नहीं।</p><p class=\"en\" lang=\"en\">This page and the voices are all in this folder. No app and no internet are needed.</p>")
        append("<p class=\"book\">हर कहानी का एक नंबर है। फ़ोल्डर का पन्ना खोलिए और वही नंबर सुनिए। · Every story has a number.</p></header>\n<main>\n")
        if (c.people.isNotEmpty()) {
            append("<nav class=\"tree\" aria-labelledby=\"fam\"><h2 id=\"fam\">परिवार <span class=\"en\" lang=\"en\">Family</span></h2><ul>")
            tree(c.people).forEach { append(leaves(c, it)) }
            append("</ul></nav>\n")
        }
        append("<h2>कहानियाँ <span class=\"en\" lang=\"en\">Stories</span></h2>\n<div class=\"quilt\">\n")
        stories.forEach { append(patch(c, it)).append('\n') }
        append("</div>\n</main>\n<script>\n").append(SCRIPT).append("</script>\n</body>\n</html>\n")
    }
}

private val CSS = """
*{box-sizing:border-box}
body{margin:0;background:#e0d3b8;color:#2b2320;font:1.1875rem/1.5 T,serif;overflow-wrap:break-word}
main,header{max-width:68rem;margin:auto;padding:1.25rem}
header{padding-top:3rem}
h1{font-size:clamp(2.2rem,8vw,4rem);line-height:1.15;margin:0;font-weight:400}
h2{font-weight:400;font-size:1.7rem;margin:2rem 0 .75rem}
h2 .en,header .en{font-size:1rem;color:#4a3b32}
header p{margin:.25rem 0}
.quilt{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,27rem),1fr));outline:2px dashed #a83a2c;outline-offset:-9px}
.patch{background-color:var(--cloth);padding:1.75rem 1.5rem 1.4rem;position:relative;min-width:0;scroll-margin:.75rem;background-image:repeating-linear-gradient(0deg,#0000 0 2px,#8a6a3a0d 2px 3px),repeating-linear-gradient(90deg,#0000 0 2px,#8a6a3a0d 2px 3px)}
.patch:target{outline:4px solid var(--dye);outline-offset:-4px}
.n{position:absolute;right:1.5rem;top:.9rem;margin:0;font-size:2.6rem;line-height:1;color:var(--dye)}
h3{margin:0 3.5rem .25rem 0;font-weight:400;font-size:1.45rem;line-height:1.35}
h3 span{display:block}
h3 .en{font-size:1rem;color:#4a3b32}
.who,.file{margin:0;color:#4a3b32;font-size:.95rem}
img{display:block;max-width:100%;max-height:24rem;margin:1rem auto 0;border:6px solid #fff8}
.cloth{margin:1rem 0 .5rem}
.js .cloth{cursor:pointer}
svg{display:block;width:100%}
path{fill:none;stroke-width:2.1;stroke-linecap:round}
.chalk{stroke:#b9a27a;display:none}
.thread{stroke:var(--dye);stroke-width:2.4}
.knot{fill:var(--dye);stroke:var(--cloth);stroke-width:2}
.sewing .chalk{display:inline}
.sewing .thread{clip-path:var(--done,inset(0 100% 100% 0))}
audio{display:block;width:100%;min-height:48px}
a{color:#7a2419}
.file{font-size:.85rem;margin-top:.25rem}
.marks{list-style:none;margin:.5rem 0 0;padding:0}
.marks a{display:inline-block;min-height:48px;padding:.6rem 0}
.words{margin:.6rem 0 0;font-size:1.15rem;white-space:pre-line}
.also{font-size:1rem;color:#4a3b32}
.tree ul{list-style:none;margin:0;padding:0 0 0 clamp(.75rem,4vw,2rem);border-left:2px dashed #27466b}
.tree>ul{padding:0;border:0}
.tree li{padding:.4rem 0}
.couple{display:flex;flex-wrap:wrap;gap:.5rem}
.hear{display:inline-flex;flex-direction:column;min-height:3.5rem;justify-content:center;padding:.5rem 1.1rem;background:#f3e8d6;color:#2b2320;text-decoration:none;border:2px solid #27466b;line-height:1.3}
.still{border-style:dashed;border-color:#6f604f}
.hear b{font-weight:400;font-size:1.3rem}
small{font-size:.9rem;color:#4a3b32}
:focus-visible{outline:4px solid #27466b;outline-offset:3px}
.book{display:none}
@media print{body{background:#fff;font-size:12pt}.tree,audio,.marks{display:none}.quilt{display:block;outline:0}.patch{break-inside:avoid;background:#fff;border-bottom:1pt dashed #999;padding:12pt 0}.sewing .thread{clip-path:none}.sewing .chalk{display:none}a{color:inherit;text-decoration:none}.book{display:block}}
"""

private val SCRIPT = """
document.documentElement.classList.add('js');
var all=[].slice.call(document.querySelectorAll('audio'));
all.forEach(function(a){
var p=a.closest('.patch'),s=p.querySelector('svg');
p.querySelectorAll('[data-t]').forEach(function(m){m.onclick=function(e){e.preventDefault();at(a,function(){a.currentTime=+m.dataset.t})}});
a.addEventListener('play',function(){all.forEach(function(b){if(b!==a)b.pause()});sew()});
a.addEventListener('seeked',sew);
a.addEventListener('ended',function(){if(s)s.classList.remove('sewing')});
function sew(){if(!s)return;s.classList.add('sewing');var n=+s.dataset.n,per=+s.dataset.per,rows=Math.ceil(n/per),done=(a.currentTime/(a.duration||1))*n,r=Math.floor(done/per),x=8+(done%per)*6,W=per*6+12;
if(matchMedia('(prefers-reduced-motion: reduce)').matches){r=Math.min(rows,r+1);x=0}
s.querySelector('.thread').style.setProperty('--done','path("M0 0H'+W+'V'+r*34+'H'+x+'V'+(r+1)*34+'H0Z")');
if(!a.paused)requestAnimationFrame(sew)}
if(s){p.querySelector('.cloth').onclick=function(e){var b=s.getBoundingClientRect(),n=+s.dataset.n,per=+s.dataset.per,rows=Math.ceil(n/per),i=Math.floor((e.clientY-b.top)/b.height*rows)*per+((e.clientX-b.left)/b.width*(per*6+12)-8)/6;
at(a,function(){a.currentTime=Math.max(0,Math.min(1,i/n))*a.duration})}}
});
function at(a,go){function now(){go();a.play()}if(a.readyState)now();else{a.addEventListener('loadedmetadata',now,{once:true});a.load()}}
document.querySelectorAll('[data-story]').forEach(function(h){h.addEventListener('click',function(){var a=document.getElementById(h.dataset.story).querySelector('audio');a.currentTime=0;a.play()})});
"""

fun readme(c: Quilt): String {
    val (hi, en) = title(c)
    return """$hi
$en

यह क्या है
इस फ़ोल्डर में हमारे अपनों की आवाज़ में उनकी कहानियाँ हैं।
index.html को खोलिए (उसे छूइए या उस पर दो बार क्लिक कीजिए)। इंटरनेट की ज़रूरत नहीं।
audio/ में हर कहानी एक साधारण आवाज़ की फ़ाइल है, उसी नंबर से जो पन्ने और किताब में है। कोई भी प्लेयर उसे बजा देगा।
इसकी कई प्रतियाँ बनाइए और घर वालों को दीजिए।

What this is
This folder holds stories told by our own people, in their own voices.
Open index.html (touch it, or double-click it). No internet is needed.
In audio/ each story is an ordinary sound file, with the same number as on the page and in the book. Any player will play it.
photos/ holds ordinary pictures. stories.json holds the same words for a computer.
Make several copies and give them to family.

Is it still whole? / क्या सब सही सलामत है?
On a computer, in this folder:   sha256sum -c SHA256SUMS.txt
"""
}
