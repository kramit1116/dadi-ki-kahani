package dadi.app

import android.Manifest
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dadi.core.BadCopy
import dadi.core.Branch
import dadi.core.Held
import dadi.core.Join
import dadi.core.NOBODY
import dadi.core.Opened
import dadi.core.Person
import dadi.core.Question
import dadi.core.Quilt
import dadi.core.SILENCE
import dadi.core.Story
import dadi.core.Vault
import dadi.core.clock
import dadi.core.dyeOf
import dadi.core.gendered
import dadi.core.join
import dadi.core.newId
import dadi.core.sayDate
import dadi.core.title
import dadi.core.tree
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import kotlin.concurrent.thread

/** Every screen. `page` says which, `arg` who or what it is about. */
class MainActivity : Activity() {
    var page = "home"
        private set
    private var arg = ""
    private val behind = ArrayList<Pair<String, String>>()
    private lateinit var words: Words
    private val vault: Vault get() = Store.vault(this)
    private val quilt: Quilt get() = vault.load()
    private val handler = Handler(Looper.getMainLooper())
    var player: Player = PhonePlayer()
    private var playingId: String? = null
    private var notice: String? = null
    private val skipped = HashSet<String>()
    private var chosen: Question? = null
    /** The story whose marks, words and the rest have been unfolded. */
    private var opened: String? = null
    /** The story whose patch has already been laid into the quilt before their eyes. */
    private var laid: String? = null
    private var own: String? = null
    private var filter = ""
    private var draft: Person? = null
    private var draftAfter = ""
    private var incoming: Opened? = null
    private var confirming = false
    private var busy = false
    private var afterPermission: (() -> Unit)? = null
    private var ticker: Runnable? = null

    override fun onCreate(state: Bundle?) {
        setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        super.onCreate(state)
        words = Store.words(this)
        if (vault.repair()) notice = words.repaired
        vault.sweep(Store.now())
        vault.tidy()
        Tape.recovered = { if (!isDestroyed && page == "home") render() }
        Tape.recover(this)
        page = state?.getString("page") ?: "home"
        arg = state?.getString("arg") ?: ""
        state?.getStringArrayList("behind")?.forEach { behind.add(it.substringBefore('|') to it.substringAfter('|')) }
        state?.getBundle("draft")?.let { draft = personOf(it) }
        draftAfter = state?.getString("after") ?: ""
        own = state?.getString("own")
        photoFor = state?.getString("photoFor") ?: ""
        opened = state?.getString("opened")
        laid = state?.getString("laid")
        chosen = state?.getString("chosen")?.let { Store.questions()[it] }
        if (Tape.on) { page = "record"; arg = Tape.story!!.id }
        else if (page == "record" || page == "join") page = "home"
        render()
        if (Build.VERSION.SDK_INT >= 33) onBackInvokedDispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT) { goBack() }
    }

    override fun onSaveInstanceState(out: Bundle) {
        typed?.invoke()
        super.onSaveInstanceState(out)
        out.putString("page", page); out.putString("arg", arg); out.putString("after", draftAfter)
        out.putStringArrayList("behind", ArrayList(behind.map { "${it.first}|${it.second}" }))
        draft?.let { out.putBundle("draft", bundle(it)) }
        own?.let { out.putString("own", it) }
        out.putString("photoFor", photoFor)
        opened?.let { out.putString("opened", it) }
        laid?.let { out.putString("laid", it) }
        chosen?.let { out.putString("chosen", it.id) }
    }

    override fun onDestroy() {
        ticker?.let(handler::removeCallbacks)
        player.stop()
        super.onDestroy()
    }

    /** An app that stays open for a week still has to let go of what was taken out. */
    override fun onStart() {
        super.onStart()
        val before = quilt.stories.size
        vault.sweep(Store.now())
        if (drawn.isNotEmpty() && quilt.stories.size != before) render()
    }

    override fun onStop() {
        super.onStop()
        // A story goes on being recorded with the screen off; listening does not go on behind other apps.
        if (!isChangingConfigurations) player.pause()
    }

    // ---- Moving between pages ----

    fun go(to: String, about: String = "") {
        typed?.invoke(); typed = null
        if (to == "story") opened = null
        behind.add(page to arg)
        show(to, about)
    }

    private fun show(to: String, about: String = "") {
        page = to; arg = about
        render()
    }

    private fun home() { behind.clear(); draft = null; show("home") }

    fun goBack() {
        typed?.invoke(); typed = null
        if (page == "record") { confirming = true; render(); return }
        if (page == "home") { finish(); return }
        val (to, about) = behind.removeLastOrNull() ?: ("home" to "")
        if (to == "record" || to == "after" || to == "join") home() else show(to, about)
    }

    // Android 12 and older come here; newer ones through the callback in onCreate.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() = goBack()

    private var typed: (() -> Unit)? = null

    fun render() {
        ticker?.let(handler::removeCallbacks); ticker = null
        if (page != "story" && page != "tree" && page != "agreed") { player.stop(); playingId = null }
        // Words half written are kept before the screen is drawn again.
        typed?.invoke(); typed = null
        val body = column()
        val night = page == "record"
        when (page) {
            "home" -> homePage(body)
            "person" -> personPage(body)
            "ask" -> askPage(body)
            "question" -> questionPage(body)
            "record" -> recordPage(body)
            "agreed" -> agreedPage(body)
            "after" -> afterPage(body)
            "who" -> whoPage(body)
            "story" -> storyPage(body)
            "tree" -> treePage(body)
            "drawer" -> drawerPage(body)
            "give" -> givePage(body)
            "join" -> joinPage(body)
            else -> homePage(body)
        }
        if (page != "home" && page != "record" && page != "after") {
            body.addView(button(words.back, plain = true) { goBack() }.tagged("back").top(20))
        }
        body.setPadding(dp(20), dp(20), dp(20), dp(40))
        val colour = if (night) Look.NIGHT else Look.SHEET
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            background = Look.cloth(this@MainActivity, colour)
            addView(body, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            setOnApplyWindowInsetsListener { v, insets ->
                @Suppress("DEPRECATION")
                v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
                insets
            }
        }
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (night) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or (if (Build.VERSION.SDK_INT >= 27) View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0)
        @Suppress("DEPRECATION")
        run { window.statusBarColor = colour; if (Build.VERSION.SDK_INT >= 27) window.navigationBarColor = colour }
        if (night) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); dim(false) }
        val here = "$page $arg"
        val at = if (here == drawn) this.scroll?.scrollY ?: 0 else 0
        drawn = here
        this.scroll = scroll
        setContentView(scroll)
        if (at > 0) scroll.post { scroll.scrollTo(0, at) }
    }

    private var drawn = ""
    private var scroll: ScrollView? = null

    private fun <T : View> T.tagged(t: String): T { tag = t; return this }

    private fun LinearLayout.title(t: String, colour: Int = Look.WORDS, sp: Int = 30) = addView(text(t, sp, colour).heading())
    private fun LinearLayout.line(t: String, sp: Int = 19, colour: Int = Look.QUIET, gap: Int = 8) = addView(text(t, sp, colour).top(gap))
    private fun LinearLayout.big(t: String, tag: String, fill: Int = Look.MADDER, gap: Int = 16, click: () -> Unit) =
        addView(button(t, fill = fill, sp = 24, click = click).tagged(tag).apply { minHeight = dp(80); minimumHeight = dp(80) }.top(gap))
    private fun LinearLayout.act(t: String, tag: String, gap: Int = 12, colour: Int = Look.WORDS, click: () -> Unit) =
        addView(button(t, colour = colour, click = click).tagged(tag).top(gap))

    private fun today() = Instant.ofEpochMilli(Store.now()).atZone(ZoneId.systemDefault()).toLocalDate().toString()

    private fun change(how: (Quilt) -> Quilt) { vault.change(how) }

    // ---- Home ----

    private fun homePage(body: LinearLayout) {
        val q = quilt
        body.addView(button(words.otherLanguage, plain = true, sp = 17) {
            Store.hindi(this, !words.hi); words = Store.words(this); render()
        }.tagged("language"), LinearLayout.LayoutParams(-2, -2).apply { gravity = android.view.Gravity.END })
        body.title(words.appName, sp = 34)

        notice?.let { body.line(it, 19, Look.MADDER); notice = null }
        if (Tape.recovering) body.line(words.cutting, 21, Look.WORDS, 16)
        Tape.unfinishedNote(this)?.let { body.line(it, 21, Look.MADDER, 16) }
        Tape.cutOff.lastOrNull { q.story(it) != null }?.let { id ->
            body.line(words.cutOff, 21, Look.WORDS, 16)
            body.act(words.hearIt, "hear-cut") { Tape.cutOff.clear(); go("story", id) }
        }
        val stories = q.stories.filter { it.out == 0L }
        // What could go into a copy and has not, and what cannot go, and why.
        val alone = stories.count { it.id !in Store.given(this) && q.held(it) == null }
        for ((person, held) in stories.filter { q.held(it) == Held.NO_YES }.groupBy { it.person }) {
            val name = q.person(person)?.name ?: continue
            // The asking is not one of their stories. With nothing else, they were asked and the answer is missing.
            val told = held.count { !it.consent }
            body.line(if (told == 0) words.askedNoAnswer(name) else words.needsYes(name, told), 19, Look.MADDER, 12)
            body.act(if (told == 0) words.didTheyAgree else words.askThem(name), "yes-$person") { askFor(person) }
        }
        stories.count { q.held(it) == Held.NOBODY }.takeIf { it > 0 }?.let { body.line(words.whoseStays(it), 19, Look.QUIET, 12) }
        stories.count { q.held(it) == Held.PRIVATE }.takeIf { it > 0 }?.let { body.line(words.keptToSelf(it), 19, Look.QUIET, 12) }
        if (alone > 0) {
            body.line(words.onlyHere(alone), 19, Look.QUIET, 12)
            body.addView(button(words.giveCopy, plain = true, sp = 19) { go("give") }.tagged("give-copy"))
        }
        // With nothing recorded yet, the way in is to sit together; later the red button leads.
        val first = stories.isEmpty()
        val talking = { record(Story(id = newId(), number = 0, person = NOBODY, told = today())) }
        if (!first) body.big(words.justTalking, "just-talking", gap = 20) { talking() }

        body.addView(text(words.sitTogether, 24).heading().top(28))
        if (first) {
            body.line(words.firstTaste)
            Store.questions()["house-1"]?.let { body.line(if (words.hi) it.hi(null) else it.en, 30, Look.WORDS, 12) }
        }
        val people = q.people.filter { it.gone == null }.sortedWith(compareBy({ it.born ?: Int.MAX_VALUE }, { it.name }))
        for (p in people) {
            val more = listOf(p.call, p.language).filter { it.isNotEmpty() }.joinToString(" · ")
            body.act(if (more.isEmpty()) p.name else "${p.name}\n$more", "sit-${p.id}", colour = Look.DYES[dyeOf(q, p.id)]) { sitWith(p.id) }
        }
        val add = { draft = Person(newId(), "", language = ""); draftAfter = "ask"; go("person") }
        if (first && people.isEmpty()) body.big(words.whoWillSpeak, "add-person") { add() } else body.act(words.whoWillSpeak, "add-person") { add() }
        if (first) body.act(words.justTalking, "just-talking", gap = 28, colour = Look.MADDER) { talking() }

        if (!first) body.addView(text(words.listen, 24).heading().top(28))
        val speakers = stories.map { it.person }.distinct()
        if (speakers.size > 1 && stories.size > 3) {
            val chips = LinearLayout(this)
            for (id in listOf("") + speakers) {
                val label = if (id.isEmpty()) words.everyone else q.person(id)?.name ?: words.whoWasThat
                chips.addView(button(label, fill = if (filter == id) Look.INDIGO else 0, sp = 18) { filter = id; render() }.tagged("filter-$id"), LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) })
            }
            body.addView(android.widget.HorizontalScrollView(this).apply { addView(chips) }.top(8))
        }
        if (filter !in speakers) filter = ""
        for (s in stories.filter { filter.isEmpty() || it.person == filter }.sortedWith(compareBy({ it.told }, { it.number }, { it.id }))) body.addView(patch(q, s).top(10))

        if (q.people.isNotEmpty()) body.act(words.tree, "tree", gap = 28) { go("tree") }
        body.act(words.give, "give") { go("give") }
        if (q.stories.any { it.out != 0L }) body.act(words.drawer, "drawer") { go("drawer") }
    }

    private fun heading(s: Story, woman: Boolean?) = when {
        s.consent -> words.theAsking
        s.questionId.isNotEmpty() -> Store.questions()[s.questionId]?.let { if (words.hi) it.hi(woman) else it.en } ?: if (words.hi) s.questionHi else s.questionEn
        s.questionHi.isNotEmpty() -> if (words.hi) s.questionHi else s.questionEn
        else -> words.justTalked
    }

    /** One story as a patch of the quilt. */
    private fun patch(q: Quilt, s: Story): View {
        val dye = dyeOf(q, s.person)
        val name = q.person(s.person)?.name ?: words.whoWasThat
        val number = if (s.consent) "0" else "${s.number}"
        val title = heading(s, q.person(s.person)?.woman)
        val top = LinearLayout(this).apply { isBaselineAligned = false }
        top.addView(text(title, 21), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(text(number, 34, Look.DYES[dye]))
        val shownMs = 12_000L
        val thread = ThreadView(this, Look.DYES[dye]).apply {
            levels = dadi.core.Stitches.decode(s.stitches).let { l -> l.copyOf(minOf(l.size, 8 * 12)) }
            val drawn = minOf(s.ms, shownMs)
            if (drawn > 0) knots = s.marks.filter { it.ms < drawn }.map { it.ms.toFloat() / drawn }
        }
        return column(top, text("$name · ${clock(s.ms)}", 17, Look.QUIET), thread).apply {
            background = Look.cloth(this@MainActivity, Look.CLOTHS[dye], stitched = true, edge = Look.DYES[dye])
            setPadding(dp(18), dp(16), dp(18), dp(16))
            isClickable = true; isFocusable = true
            foreground = android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000), null, android.graphics.drawable.ColorDrawable(-1))
            contentDescription = "$number. $title. $name. ${clock(s.ms)}"
            tag = "patch-${s.id}"
            setOnClickListener { go("story", s.id) }
        }
    }

    private fun sitWith(person: String) {
        skipped.clear(); chosen = null; own = null
        if (quilt.consentOf(person) == null) askFor(person) else go("question", person)
    }

    /** An asking already recorded waits for its answer; otherwise ask. */
    private fun askFor(person: String, instead: Boolean = false) {
        val waiting = quilt.unanswered(person)
        val to = if (waiting != null) "agreed" else "ask"
        val about = waiting?.id ?: person
        if (instead) show(to, about) else go(to, about)
    }

    // ---- A person ----

    private fun bundle(p: Person) = Bundle().apply {
        putString("id", p.id); putString("name", p.name); putString("call", p.call); putString("born", p.born?.toString()); putString("gone", p.gone?.toString())
        putString("woman", p.woman?.toString()); putString("language", p.language); putStringArrayList("parents", ArrayList(p.parents)); putString("partner", p.partner); putString("photo", p.photo)
    }

    private fun personOf(b: Bundle) = Person(
        b.getString("id")!!, b.getString("name")!!, b.getString("call")!!, b.getString("born")?.toIntOrNull(), b.getString("gone")?.toIntOrNull(), b.getString("woman")?.toBoolean(),
        b.getString("language")!!, b.getStringArrayList("parents")!!, b.getString("partner"), b.getString("photo"),
    )

    private fun LinearLayout.field(label: String, value: String, tag: String, number: Boolean = false, lines: Int = 1): EditText {
        addView(text(label, 18, Look.QUIET).top(16))
        val e = EditText(this@MainActivity).apply {
            setText(value); this.tag = tag
            textSize = 22f; typeface = Look.face(context); setTextColor(Look.WORDS)
            background = Look.cloth(context, Look.COTTON)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            minHeight = dp(56)
            inputType = if (number) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT or (if (lines > 1) InputType.TYPE_TEXT_FLAG_MULTI_LINE else InputType.TYPE_TEXT_FLAG_CAP_WORDS)
            if (lines > 1) { minLines = lines; gravity = android.view.Gravity.TOP }
            contentDescription = label
        }
        addView(e.top(4))
        return e
    }

    private fun LinearLayout.choices(label: String, options: List<Pair<String, String>>, picked: String, tag: String, pick: (String) -> Unit) {
        addView(text(label, 18, Look.QUIET).top(16))
        for (pair in options.chunked(2)) {
            val buttons = pair.map { (key, shown) ->
                button(if (key == picked) "● $shown" else shown, fill = if (key == picked) Look.INDIGO else 0, sp = 19) { typed?.invoke(); typed = null; pick(if (key == picked) "" else key); render() }
                    .tagged("$tag-$key").apply { isSelected = key == picked }
            }
            addView(row(*(if (buttons.size == 2) buttons else buttons + View(this@MainActivity)).toTypedArray()).top(8))
        }
    }

    private fun personPage(body: LinearLayout) {
        val d = draft ?: quilt.person(arg)?.also { draft = it } ?: return home()
        val others = quilt.people.filter { it.id != d.id }
        body.title(if (quilt.person(d.id) == null) words.whoWillSpeak else d.name)
        val name = body.field(words.name, d.name, "name")
        val call = body.field(words.call, d.call, "call")
        val born = body.field(words.born, d.born?.toString().orEmpty(), "born", number = true)
        val gone = body.field(words.gone, d.gone?.toString().orEmpty(), "gone", number = true)
        body.choices(words.howToAddress, listOf("true" to words.asWoman, "false" to words.asMan), d.woman?.toString().orEmpty(), "woman") { draft = draft!!.copy(woman = it.toBooleanStrictOrNull()) }
        val listed = d.language in words.languages
        body.choices(words.language, words.languages.map { it to if (it == "English") words.english else it }, d.language, "language") { draft = draft!!.copy(language = it) }
        val other = body.field(words.otherTongue, if (listed) "" else d.language, "tongue")
        if (others.isNotEmpty()) {
            body.line(words.parents, 18, gap = 16)
            for (o in others) body.addView(CheckBox(this).apply {
                text = o.name; textSize = 20f; typeface = Look.face(context); setTextColor(Look.WORDS); minHeight = dp(48)
                isChecked = o.id in d.parents; tag = "parent-${o.id}"
                setOnCheckedChangeListener { _, on -> draft = draft!!.copy(parents = if (on) draft!!.parents + o.id else draft!!.parents - o.id) }
            })
            body.choices(words.partner, others.map { it.id to it.name }, d.partner.orEmpty(), "partner") { draft = draft!!.copy(partner = it.ifEmpty { null }) }
        }
        d.photo?.let { body.addView(picture(vault.photo(it), d.name).top(12)) }
        body.act(words.photoOfThem, "person-photo", gap = 16) { typed?.invoke(); photo("person") }
        typed = {
            fun year(e: EditText) = e.text.toString().toIntOrNull()?.takeIf { it in 1800..2200 }
            val tongue = other.text.toString().trim()
            draft = draft?.copy(name = name.text.toString().trim(), call = call.text.toString().trim(), born = year(born), gone = year(gone), language = tongue.ifEmpty { if (listed || draft!!.language in words.languages) draft!!.language else "" })
        }
        body.big(words.save, "save-person") {
            typed?.invoke(); typed = null
            val p = draft!!
            if (p.name.isEmpty()) { toast(words.needName); render() } else {
                change { it.with(p.copy(changed = Store.now())) }
                draft = null
                val after = draftAfter
                draftAfter = ""
                behind.removeLastOrNull()?.let { page = it.first; arg = it.second }
                when {
                    after == "ask" && p.gone == null -> sitWith(p.id)
                    after.startsWith("assign:") -> assign(after.substringAfter(':'), p.id)
                    else -> render()
                }
            }
        }
    }

    // ---- Asking first ----

    private fun askPage(body: LinearLayout) {
        val p = quilt.person(arg) ?: return home()
        val quick = quilt.stories.any { it.person == p.id && !it.consent }
        body.title(words.askTitle)
        body.line(words.forPerson(p.name))
        if (quick) body.line(words.mayWeKeep, 21, Look.WORDS, 16)
        body.line(words.askReadAloud, 19, Look.QUIET, 20)
        body.addView(text(words.askScript, 25).apply {
            background = Look.cloth(context, Look.COTTON, stitched = true); setPadding(dp(22), dp(22), dp(22), dp(22))
        }.top(10))
        body.big(words.startAsking, "start-asking") { record(Story(id = newId(), number = 0, person = p.id, consent = true, told = today())) }
        if (quick) body.act(words.saidNo, "said-no", gap = 28, colour = Look.MADDER) { saidNo(p.id) }
        else body.act(words.notToday, "not-today") { notice = words.allRight; home() }
    }

    private fun agreedPage(body: LinearLayout) {
        val s = quilt.story(arg) ?: return home()
        val name = quilt.person(s.person)?.name.orEmpty()
        body.title(words.didTheyAgree)
        if (name.isNotEmpty()) body.line(words.forPerson(name))
        if (s.person in quilt.no) body.line(words.saidNoBefore, 21, Look.MADDER, 16)
        val levels = dadi.core.Stitches.decode(s.stitches)
        if (levels.isNotEmpty() && levels.maxOf { it.toInt() and 0xff } < 110) body.line(words.faint, 21, Look.MADDER, 16)
        body.line("${clock(s.ms)}", 19)
        if (playingId != s.id) { player.stop(); playingId = null }
        body.act(if (playingId == s.id) words.pause else words.hearAsking, "hear-asking") {
            if (playingId == s.id) { player.stop(); playingId = null; render() } else {
                playingId = s.id
                player.play(vault.audio(s), 0) { playingId = null; if (page == "agreed" && !isDestroyed) render() }
                render()
            }
        }
        body.big(words.saidYes, "said-yes") {
            change { it.saidYes(s.id, Store.now()) }
            if (quilt.stories.any { it.person == s.person && !it.consent }) { notice = words.kept; home() } else { behind.clear(); behind.add("home" to ""); show("question", s.person) }
        }
        body.act(words.saidNo, "said-no", gap = 28, colour = Look.MADDER) { saidNo(s.person) }
        body.act(words.askAgain, "ask-again", gap = 28) { vault.remove(s.id); show("ask", s.person) }
    }

    /**
     * Their no holds at once, but a slip of the thumb must not cost a voice. The asking and what was just said go
     * straight away. Anything more is asked about, and waits its seven days in the drawer.
     */
    private fun saidNo(person: String) {
        val theirs = quilt.stories.filter { it.person == person }
        val told = theirs.filter { !it.consent }
        // An asking that never had a yes holds no story to lose, on whatever day the no comes.
        val justNow = theirs.none { it.agreed } &&
            (told.isEmpty() || (told.size == 1 && theirs.all { it.told == today() && it.out == 0L }))
        val here = theirs.filter { it.out == 0L }
        fun done() { player.stop(); playingId = null; notice = words.allRight; home() }
        /** Their no is written down, and no yes of theirs stands any more, also for a story brought back. */
        fun refuse(how: (Quilt) -> Quilt) {
            val now = Store.now()
            change { q -> how(q.saidNo(person, now)) }
        }
        if (justNow) {
            refuse { it }
            for (s in theirs) vault.remove(s.id)
            done()
        } else if (here.isEmpty()) {
            refuse { q -> q.copy(stories = q.stories.map { if (it.person != person) it else it.copy(agreed = false) }) }
            done()
        } else {
            val name = quilt.person(person)?.name.orEmpty()
            AlertDialog.Builder(this).setMessage(words.saidNoAsk(name, here.count { !it.consent }))
                .setPositiveButton(words.yesTakeOut) { _, _ ->
                    // No yes of theirs stands any more, also for a story brought back.
                    val now = Store.now()
                    refuse { q -> q.copy(stories = q.stories.map { if (it.person != person) it else it.copy(out = if (it.out != 0L) it.out else now, why = "", agreed = false, changed = now) }) }
                    done()
                }
                .setNegativeButton(words.cancel, null).show()
        }
    }

    // ---- A question ----

    private fun asked(person: String) = quilt.stories.filter { it.person == person && !it.consent }.sortedBy { it.number }.map { it.questionId }.filter { it.isNotEmpty() }

    private fun pickQuestion(person: String): Question? {
        val p = quilt.person(person)
        val had = asked(person)
        val told = quilt.stories.count { it.person == person && !it.consent }
        return Store.questions().next(had, told, p?.language.orEmpty(), skipped) ?: Store.questions().next(had, told, p?.language.orEmpty()).also { skipped.clear() }
    }

    private fun questionPage(body: LinearLayout) {
        val p = quilt.person(arg) ?: return home()
        if (chosen == null && own == null) chosen = pickQuestion(p.id)
        body.line(words.forPerson(p.name), gap = 0)
        val q = chosen
        val shown = own ?: q?.let { if (words.hi) it.hi(p.woman) else it.en } ?: words.justTalked
        body.addView(text(shown, 34).heading().tagged("question").apply { setPadding(0, dp(24), 0, dp(8)) })
        if (own == null && q != null) {
            body.line(if (words.hi) q.en else q.hi(p.woman), 18)
            if (Store.questions().themes.first { it.id == q.theme }.hard) body.line(words.ifItFeelsRight, 19, Look.MADDER)
        }
        val room = Store.roomSeconds(this)
        if (room < 60) body.line(words.noRoom, 21, Look.MADDER, 20) else {
            if (room < 3600) body.line(words.room(room / 60), 19, Look.MADDER, 16)
            body.big(words.beginRecording, "record", gap = 32) {
                val question = chosen
                val mine = own
                record(
                    Story(
                        id = newId(), number = 0, person = p.id, told = today(), questionId = if (mine == null) question?.id.orEmpty() else "",
                        questionHi = mine ?: question?.hi(p.woman).orEmpty(), questionEn = mine ?: question?.en.orEmpty(),
                    ),
                )
            }
        }
        body.act(words.another, "another", gap = 20) { chosen?.let { skipped.add(it.id) }; chosen = null; own = null; render() }
        body.act(words.ownQuestion, "own") { ask(words.writeQuestion, "") { if (it.isNotBlank()) { own = it.trim(); render() } } }
        body.act(words.about(p.name), "change-person") { draft = p; draftAfter = ""; go("person", p.id) }
    }

    private fun ask(label: String, value: String, done: (String) -> Unit) {
        val e = EditText(this).apply { setText(value); textSize = 22f; tag = "ask-field"; contentDescription = label }
        AlertDialog.Builder(this).setTitle(label).setView(e)
            .setPositiveButton(words.ok) { _, _ -> done(e.text.toString()) }
            .setNegativeButton(words.cancel, null).show()
    }

    // ---- Recording ----

    private fun record(story: Story) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            afterPermission = { record(story) }
            val wanted = if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS) else arrayOf(Manifest.permission.RECORD_AUDIO)
            requestPermissions(wanted, 1)
            return
        }
        if (Store.roomSeconds(this) < 60) { toast(words.noRoom); return }
        confirming = false
        player.stop()
        if (!Tape.start(this, story)) { toast(words.micBusy); return }
        RecordService.start(this)
        window.decorView.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        confirming = false
        go("record", story.id)
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        val then = afterPermission
        afterPermission = null
        if (code != 1) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) then?.invoke()
        else AlertDialog.Builder(this).setMessage(words.needMic)
            .setPositiveButton(words.allowMic) { _, _ -> startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
            .setNegativeButton(words.cancel, null).show()
    }

    private fun recordPage(body: LinearLayout) {
        val s = Tape.story ?: return home()
        val p = quilt.person(s.person)
        val light = Look.COTTON
        val q = s.questionId.takeIf { it.isNotEmpty() }?.let { Store.questions()[it] }
        val shown = when {
            s.consent -> words.askScript
            s.questionId.isEmpty() && s.questionHi.isEmpty() -> ""
            q != null -> if (words.hi) q.hi(p?.woman) else q.en
            else -> s.questionHi
        }
        // The thread is running before the question is there, so that the asking is in it, and whatever she says to it.
        val question = text(shown, if (s.consent) 23 else 32, light).tagged("question")
        if (!s.consent && Tape.ms < 1000 && ValueAnimator.areAnimatorsEnabled()) {
            question.alpha = 0.15f
            question.animate().alpha(1f).setStartDelay(1000).setDuration(500).start()
        }
        body.addView(question)
        val thread = ThreadView(this, Look.DYES[1].let { android.graphics.Color.parseColor("#e58a6c") }, Look.QUIET).apply { keepRows = 4; levels = Tape.levels(); tag = "thread"; contentDescription = words.recording }
        body.addView(thread.top(24))
        val time = text(clock(Tape.ms), 22, Look.CHALK, centre = true).tagged("time")
        body.addView(time.top(8))
        val prompt = text("", 24, Look.CHALK, centre = true).tagged("prompt").apply { minLines = 2 }
        body.addView(prompt.top(8))
        if (confirming) {
            body.big(words.yesDone, "yes-done") { stopRecording() }
            body.big(words.keepOn, "keep-on", fill = Look.INDIGO) { confirming = false; render() }
        } else {
            body.big(words.markThis, "mark", fill = Look.INDIGO) { Tape.mark(this); toast(words.marked) }
            body.big(words.thatWasIt, "that-was-it") { confirming = true; render() }
        }
        var asked = 0
        ticker = object : Runnable {
            override fun run() {
                if (Tape.stopped != null || !Tape.on || Store.roomSeconds(this@MainActivity, Tape.ms) < 60) {
                    val why = Tape.stopped
                    if (Tape.on) { notice = if (why == "mic") words.endedMic else words.endedFull; stopRecording(forced = true) }
                    return
                }
                val levels = Tape.levels()
                if (levels.size != thread.levels.size) thread.levels = levels
                time.say(clock(Tape.ms))
                val room = Store.roomSeconds(this@MainActivity, Tape.ms)
                // The line for a long silence makes no sound: a screen reader would speak into her silence.
                prompt.accessibilityLiveRegion = if (Tape.interrupted || room < 300) View.ACCESSIBILITY_LIVE_REGION_POLITE else View.ACCESSIBILITY_LIVE_REGION_NONE
                prompt.say(when {
                    Tape.interrupted -> words.pausedForCall
                    room < 300 -> words.room(room / 60)
                    !s.consent && Tape.silentMs > 12_000 -> {
                        val (hi, en) = SILENCE[(asked / 80) % SILENCE.size]
                        asked++
                        gendered(if (words.hi) hi else en, p?.woman)
                    }
                    else -> ""
                })
                if (dimAt > 0 && Store.now() >= dimAt) dim(true)
                handler.postDelayed(this, 125)
            }
        }.also { handler.postDelayed(it, 125) }
        if (dimAt == 0L) dimAt = Store.now() + DIM
    }

    private var dimAt = 0L

    private fun dim(on: Boolean) {
        val wanted = if (on) 0.05f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (window.attributes.screenBrightness != wanted) window.attributes = window.attributes.apply { screenBrightness = wanted }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (page == "record") { dim(false); dimAt = Store.now() + DIM }
        return super.dispatchTouchEvent(event)
    }

    private fun stopRecording(forced: Boolean = false) {
        ticker?.let(handler::removeCallbacks); ticker = null
        dimAt = 0; confirming = false
        behind.removeLastOrNull()
        page = "saving"
        val body = column(text(words.saving, 28).heading()).apply { setPadding(dp(20), dp(60), dp(20), dp(20)) }
        setContentView(ScrollView(this).apply { background = Look.cloth(context, Look.SHEET); addView(body) })
        RecordService.stop(this)
        Tape.stop(this) { story, safe ->
            if (isDestroyed) return@stop
            when {
                // The home page says why, for as long as it is so.
                !safe -> home()
                story == null -> { notice = words.nothingHeard; home() }
                story.person == NOBODY -> show("who", story.id)
                story.consent -> show("agreed", story.id)
                forced -> { behind.clear(); behind.add("home" to ""); show("story", story.id) }
                else -> show("after", story.id)
            }
        }
    }

    private fun afterPage(body: LinearLayout) {
        val s = quilt.story(arg) ?: return home()
        val p = quilt.person(s.person) ?: return home()
        chosen = null; own = null
        body.title(words.kept)
        body.line(words.story(s.number) + " · " + clock(s.ms), 21)
        val q = quilt
        val last = q.stories.filter { it.out == 0L && it.id != s.id }.sortedWith(compareBy({ it.told }, { it.number }, { it.id })).takeLast(7)
        val lay = laid != s.id && ValueAnimator.areAnimatorsEnabled()
        laid = s.id
        body.addView(QuiltView(this, (last + s).map { Triple(dyeOf(q, it.person), it.number, dadi.core.Stitches.decode(it.stitches)) }, lay).apply {
            contentDescription = words.laid
            tag = "quilt"
        }.top(16))
        val settled = body.childCount
        if (p.let { quilt.consentOf(it.id) } == null) {
            body.big(words.askTitle, "ask-now") { askFor(p.id, instead = true) }
        } else {
            Store.questions()[s.questionId]?.let {
                body.line(words.nextAsk, 19, gap = 24)
                body.line(if (words.hi) it.nextHi(p.woman) else it.nextEn, 28, Look.WORDS, 8)
                body.big(words.beginRecording, "follow-up") {
                    record(Story(id = newId(), number = 0, person = p.id, told = today(), questionHi = it.nextHi(p.woman), questionEn = it.nextEn))
                }
            }
            body.act(words.askNext, "next", gap = 24) { behind.clear(); behind.add("home" to ""); show("question", p.id) }
        }
        body.act(words.enough, "enough") { home() }
        // A breath: what comes next is asked once the patch lies there.
        if (lay) for (i in settled until body.childCount) body.getChildAt(i).apply {
            alpha = 0f
            animate().alpha(1f).setStartDelay(QuiltView.LAYING).setDuration(400).start()
        }
    }

    private fun whoPage(body: LinearLayout) {
        val s = quilt.story(arg) ?: return home()
        body.title(words.whoWasThat)
        body.line(clock(s.ms))
        for (p in quilt.people.filter { it.gone == null }.sortedBy { it.name }) body.act(p.name, "who-${p.id}") { assign(s.id, p.id) }
        body.act(words.someoneNew, "who-new") { draft = Person(newId(), ""); draftAfter = "assign:${s.id}"; go("person") }
    }

    private fun assign(story: String, person: String) {
        change { q -> q.story(story)?.let { q.with(it.copy(person = person, changed = Store.now())) } ?: q }
        behind.clear(); behind.add("home" to "")
        if (quilt.consentOf(person) == null) askFor(person, instead = true) else { notice = words.kept; home() }
    }

    // ---- One story ----

    private fun picture(file: File, description: String) = ImageView(this).apply {
        setImageBitmap(bitmap(file, 1200))
        adjustViewBounds = true
        maxHeight = dp(360)
        contentDescription = description
    }

    private fun storyPage(body: LinearLayout) {
        val q = quilt
        val s = q.story(arg) ?: return home()
        val p = q.person(s.person)
        val dye = dyeOf(q, s.person)
        if (playingId != s.id) { player.stop(); playingId = null }
        body.addView(text(if (s.consent) "0" else "${s.number}", 56, Look.DYES[dye]))
        body.title(heading(s, p?.woman), sp = 28)
        body.line(listOf(p?.name ?: words.whoWasThat, p?.language.orEmpty(), sayDate(s.told, words.hi), clock(s.ms), if (s.was.isEmpty()) "" else words.was(s.was)).filter { it.isNotEmpty() }.joinToString(" · "))
        val thread = ThreadView(this, Look.DYES[dye], maxRows = 6).apply {
            levels = dadi.core.Stitches.decode(s.stitches)
            tag = "thread"
            if (s.ms > 0) knots = s.marks.map { it.ms.toFloat() / s.ms }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        thread.onTouch = { at -> playFrom(s, (at * s.ms).toLong()) }
        val time = text("", 18, Look.QUIET).tagged("time")
        val playButton = button(if (player.playing) words.pause else words.play, fill = Look.DYES[dye], sp = 28) {
            when {
                playingId != s.id -> playFrom(s, 0)
                player.playing -> { player.pause(); render() }
                else -> { player.resume(); render() }
            }
        }.tagged("play")
        playButton.minHeight = dp(88)
        body.addView(playButton.top(16))
        val patch = column(thread, time).apply {
            background = Look.cloth(context, Look.CLOTHS[dye], stitched = true, edge = Look.DYES[dye])
            setPadding(dp(18), dp(20), dp(18), dp(14))
        }
        body.addView(patch.top(12))
        if (playingId == s.id) body.act(words.fromStart, "from-start") { playFrom(s, 0) }
        // Until they have been heard, the screen is theirs: the rest waits under one quiet line.
        if (opened != s.id) {
            body.addView(button(words.more, plain = true, sp = 18, colour = Look.QUIET) { opened = s.id; render() }.tagged("more").top(28))
            if (playingId == s.id) follow(s, thread, time, playButton)
            return
        }
        if (q.held(s) == Held.NO_YES) {
            body.line(words.staysNoYes, 19, Look.MADDER, 12)
            p?.let { body.act(words.askThem(it.name), "yes-${it.id}") { askFor(it.id) } }
        }
        s.photo?.let { body.addView(picture(vault.photo(it), words.addPhoto).top(16)) }
        body.act(words.markThis, "mark") {
            val at = if (playingId == s.id) player.position else 0L
            ask(words.nameMark, "") { label -> edit(s.id) { it.copy(marks = (it.marks + dadi.core.Mark(at, label.trim())).distinct().sortedBy { m -> m.ms }) } }
        }
        for ((i, m) in s.marks.withIndex()) {
            val jump = button("${clock(m.ms)}  ${m.label}", plain = true, sp = 20, colour = Look.MADDER) { playFrom(s, m.ms) }.tagged("goto-$i")
            val rename = button(words.change, plain = true, sp = 17) { ask(words.nameMark, m.label) { label -> edit(s.id) { it.copy(marks = it.marks.map { x -> if (x == m) x.copy(label = label.trim()) else x }) } } }.tagged("rename-$i")
            val line = LinearLayout(this)
            line.addView(jump, LinearLayout.LayoutParams(0, -2, 1f)); line.addView(rename, LinearLayout.LayoutParams(-2, -2))
            body.addView(line.top(4))
        }
        val written = body.field(words.words, s.words, "words", lines = 3)
        typed = {
            val now = written.text.toString().trim()
            if (quilt.story(s.id)?.let { it.words != now } == true) edit(s.id, false) { it.copy(words = now) }
        }
        for (w in s.also) body.line(w, 18)
        body.act(words.saveWords, "save-words") { typed?.invoke(); toast(words.saved) }
        body.act(words.addPhoto, "story-photo", gap = 20) { typed?.invoke(); photo("story") }
        if (!s.consent) body.act(if (s.private) words.notInCopies else words.inCopies, "private") { typed?.invoke(); edit(s.id) { it.copy(private = !it.private) } }
        if (p != null) body.act(if (q.voiceOf(p.id)?.id == s.id) words.isInTree else words.inTree, "in-tree") {
            typed?.invoke()
            change { x -> x.copy(stories = x.stories.map { if (it.person == p.id) it.copy(chosen = it.id == s.id, changed = if (it.id == s.id) Store.now() else it.changed) else it }) }
            render()
        }
        if (p == null) body.act(words.whoWasThat, "whose") { typed?.invoke(); go("who", s.id) }
        body.act(words.takeOut, "take-out", gap = 28, colour = Look.MADDER) {
            AlertDialog.Builder(this).setMessage(words.takeOutAsk)
                .setPositiveButton(words.yesTakeOut) { _, _ -> takeOut(s) }
                .setNegativeButton(words.cancel, null).show()
        }
        if (playingId == s.id) follow(s, thread, time, playButton)
    }

    private fun takeOut(s: Story) {
        typed = null
        player.stop(); playingId = null
        // Taking out the asking takes out everything said under it.
        val which = if (s.consent) quilt.stories.filter { it.person == s.person }.map { it.id } else listOf(s.id)
        // Without the asking, a yes that came with a copy does not stand either.
        change { q -> q.copy(stories = q.stories.map { if (it.id in which) it.copy(out = Store.now(), why = "", agreed = it.agreed && it.consent) else it }) }
        home()
    }

    private fun edit(id: String, redraw: Boolean = true, how: (Story) -> Story) {
        change { q -> q.story(id)?.let { q.with(how(it).copy(changed = Store.now())) } ?: q }
        if (redraw) render()
    }

    private fun playFrom(s: Story, ms: Long) {
        typed?.invoke()
        if (playingId == s.id && player.playing) player.seek(ms) else {
            playingId = s.id
            player.play(vault.audio(s), ms) { playingId = null; if (page == "story" && !isDestroyed) { opened = s.id; render() } }
        }
        render()
    }

    private fun follow(s: Story, thread: ThreadView, time: TextView, button: TextView) {
        ticker = object : Runnable {
            override fun run() {
                if (playingId != s.id) return
                thread.sewn = if (s.ms > 0) player.position.toFloat() / s.ms else 1f
                time.say("${clock(player.position)} / ${clock(s.ms)}")
                button.say(if (player.playing) words.pause else words.play)
                handler.postDelayed(this, 100)
            }
        }.also { it.run() }
    }

    // ---- The tree ----

    private fun treePage(body: LinearLayout) {
        val q = quilt
        body.title(words.tree)
        if (q.people.isEmpty()) body.line(words.nobodyYet)
        for ((a, b) in Join.alike(q).take(2)) {
            body.line(words.oneOrTwo(listOfNotNull(a.name, a.born?.toString()).joinToString(" "), listOfNotNull(b.name, b.born?.toString()).joinToString(" ")), 19, Look.WORDS, 16)
            body.act(words.sameYes, "same-${a.id}-${b.id}") { change { Join.onePerson(it, a.id, b.id) }; render() }
            body.act(words.sameNo, "two-${a.id}-${b.id}") { change { it.twoPeople(a.id, b.id) }; render() }
        }
        fun add(branch: Branch, depth: Int) {
            val couple = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            for (p in branch.people) {
                val voice = q.voiceOf(p.id)
                val years = listOfNotNull(p.born?.toString(), p.gone?.toString()).joinToString(" – ")
                val label = listOf(p.name, listOf(p.call, years).filter { it.isNotEmpty() }.joinToString(" · "), if (voice == null) "" else if (playingId == voice.id) "♪" else words.tapToHear).filter { it.isNotEmpty() }.joinToString("\n")
                val b = button(label, fill = if (voice != null && playingId == voice.id) Look.INDIGO else 0, colour = if (voice == null) Look.QUIET else if (playingId == voice.id) Look.COTTON else Look.INDIGO, sp = 20) {
                    when {
                        voice == null -> toast(words.noVoice)
                        playingId == voice.id -> { player.stop(); playingId = null; render() }
                        else -> {
                            playingId = voice.id
                            player.play(vault.audio(voice), 0) { playingId = null; if (page == "tree" && !isDestroyed) render() }
                            render()
                        }
                    }
                }.tagged("tree-${p.id}")
                val edit = button(words.change, plain = true, sp = 17) { draft = p; draftAfter = ""; go("person", p.id) }.tagged("edit-${p.id}")
                edit.contentDescription = "${words.change}: ${p.name}"
                val line = LinearLayout(this)
                line.addView(b, LinearLayout.LayoutParams(0, -2, 1f)); line.addView(edit, LinearLayout.LayoutParams(-2, -2))
                couple.addView(line.top(8))
            }
            // Each generation sits further in, behind a sewn line. Deep families must not be squeezed off a small screen.
            val line = LinearLayout(this)
            repeat(minOf(depth, 4)) { line.addView(SewnLine(this), LinearLayout.LayoutParams(dp(20), -1)) }
            line.addView(couple, LinearLayout.LayoutParams(0, -2, 1f))
            couple.setPadding(0, dp(if (depth == 0) 16 else 6), 0, 0)
            body.addView(line)
            branch.children.forEach { add(it, depth + 1) }
        }
        tree(q.people).forEach { add(it, 0) }
        body.act(words.whoWillSpeak, "add-person", gap = 24) { draft = Person(newId(), ""); draftAfter = ""; go("person") }
    }

    // ---- The drawer ----

    private fun drawerPage(body: LinearLayout) {
        val q = quilt
        body.title(words.drawer)
        for (s in q.stories.filter { it.out != 0L }.sortedBy { it.out }) {
            body.line("${if (s.consent) 0 else s.number} · ${q.person(s.person)?.name.orEmpty()} · ${heading(s, q.person(s.person)?.woman)}", 21, Look.WORDS, 20)
            val days = maxOf(1, (Vault.DRAWER - (Store.now() - s.out) + 86_399_999) / 86_400_000)
            if (s.why.isNotEmpty()) body.line(words.takenBy(s.why), 18)
            if (s.consent && q.yes(s) && q.consentOf(s.person) == null) body.line(words.askingAway, 19, Look.MADDER)
            body.line(words.goesIn(days), 18)
            body.act(words.bringBack, "back-${s.id}") { edit(s.id) { it.copy(out = 0, why = "", stays = it.stays || it.why.isNotEmpty()) } }
            body.act(words.deleteNow, "delete-${s.id}", colour = Look.MADDER) {
                AlertDialog.Builder(this).setMessage(words.deleteNow + "?")
                    .setPositiveButton(words.deleteNow) { _, _ -> vault.remove(s.id); render() }
                    .setNegativeButton(words.cancel, null).show()
            }
        }
    }

    // ---- Copies ----

    private fun givePage(body: LinearLayout) {
        body.title(words.give)
        body.line(words.copyExplain)
        if (busy) { body.line(words.working, 23, Look.WORDS, 24); return }
        if (arg.isNotEmpty()) body.line(arg, 23, Look.WORDS, 24)
        if (quilt.forCopies().stories.isNotEmpty()) {
            body.big(words.saveFolder, "save-folder") { pick(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 10) }
            body.big(words.saveZip, "save-zip", fill = Look.INDIGO) {
                pick(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE, copyName() + ".zip"), 11)
            }
        }
        body.act(words.joinZip, "join-zip", gap = 28) { pick(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 12) }
        body.act(words.joinFolder, "join-folder") { pick(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 13) }
    }

    fun copyName(): String {
        val name = dadi.core.latin(quilt.name.ifEmpty { quilt.people.minByOrNull { it.born ?: 9999 }?.name.orEmpty() })
            .map { if (it.isLetterOrDigit() && it.code < 128) it else ' ' }.joinToString("").trim().split(Regex(" +")).joinToString("-") { w -> w.replaceFirstChar { it.uppercase() } }
        return "${name.ifEmpty { "Kahaniyan" }}-${today()}"
    }

    private fun pick(intent: Intent, code: Int) {
        try { startActivityForResult(intent, code) } catch (e: ActivityNotFoundException) { toast(words.copyFailed) }
    }

    /** A long job off the screen's thread, then what it said, on it. */
    private fun work(job: () -> String, failed: (Throwable) -> String = { words.copyFailed }) {
        busy = true
        if (page == "give") render() else show("give")
        val app = this
        Tape.background {
            val said = runCatching(job).getOrElse(failed)
            app.runOnUiThread { busy = false; if (!isDestroyed) { if (incoming != null) go("join") else show("give", said) } }
        }
    }

    /** The first copy gives the collection the name it is known by afterwards. */
    private fun named() {
        change { q -> if (q.name.isNotEmpty()) q else q.copy(name = q.people.filter { p -> q.stories.any { it.person == p.id } }.minByOrNull { it.born ?: 9999 }?.name.orEmpty()) }
    }

    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        if (code == 20 || code == 21) return photoBack(code, result, data)
        val uri = data?.data ?: return
        if (result != RESULT_OK) return
        val c = applicationContext
        val bad: (Throwable) -> String = { words.notACopy }
        when (code) {
            10 -> { named(); val name = copyName(); work({ said(Give.folder(c, uri, name)) }) }
            11 -> { named(); work({ said(Give.zip(c, uri)) }) }
            12 -> work({ incoming = Give.fromZip(c, contentResolver.openInputStream(uri)!!); "" }, bad)
            13 -> work({ incoming = Give.fromFolder(c, uri); "" }, bad)
        }
    }

    private fun said(copy: Give.Copied?) = when {
        copy == null -> words.notWhole
        copy.missing == 0 -> words.whole(copy.stories)
        else -> words.whole(copy.stories) + "\n" + words.leftOut(copy.missing)
    }

    private fun joinPage(body: LinearLayout) {
        val theirs = incoming ?: return home()
        val report = Join.into(quilt, theirs.collection, now = Store.now())
        body.title(words.give)
        body.line(words.theirs(title(theirs.collection).let { if (words.hi) it.first else it.second }, report.stories, report.fresh), 24, Look.WORDS, 16)
        if (theirs.damaged.isNotEmpty()) body.line(words.damaged(theirs.damaged.size), 19, Look.MADDER)
        if (report.takenOut.isNotEmpty()) {
            body.line(words.theyTookOut, 19, Look.MADDER, 16)
            val q = quilt
            for (s in report.takenOut) body.line("${if (s.consent) 0 else s.number} · ${q.person(s.person)?.name.orEmpty()} · ${heading(s, q.person(s.person)?.woman)}", 19, Look.WORDS)
        }
        for (p in report.saidNo) body.line(words.theirNo(p.name), 19, Look.MADDER, 16)
        body.big(words.joinNow, "join-now") {
            val done = runCatching { join(vault, theirs, Store.now()) }.getOrNull()
            // What came from a copy is, by that, not only here.
            done?.let { Store.gave(this, theirs.collection.stories.map { it.id }) }
            incoming = null
            behind.removeLastOrNull()
            show("give", done?.let { words.joined(it.fresh) } ?: words.copyFailed)
        }
    }

    // ---- Photos ----

    private var photoFor = ""

    private fun photo(kind: String) {
        photoFor = if (kind == "story") "story:$arg" else "person"
        AlertDialog.Builder(this).setItems(arrayOf(words.camera, words.gallery)) { _, which ->
            if (which == 0) {
                Files.shot(this).apply { delete(); createNewFile() }
                pick(Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, Files.uri(this)).addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION), 20)
            } else pick(Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 21)
        }.show()
    }

    /** Kept as a JPEG of at most 2000 pixels, turned the way it was taken. */
    fun keepPhoto(source: () -> java.io.InputStream): String? = runCatching {
        val tmp = File(cacheDir, "photo")
        source().use { from -> tmp.outputStream().use { from.copyTo(it) } }
        var b = bitmap(tmp, 2000) ?: return null
        val turn = runCatching {
            when (android.media.ExifInterface(tmp.path).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) { 3 -> 180f; 6 -> 90f; 8 -> 270f; else -> 0f }
        }.getOrDefault(0f)
        if (turn != 0f) b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, android.graphics.Matrix().apply { postRotate(turn) }, true)
        val name = "p-${newId()}.jpg"
        FileOutputStream(vault.photo(name)).use { b.compress(Bitmap.CompressFormat.JPEG, 88, it); it.fd.sync() }
        tmp.delete()
        name
    }.getOrNull()

    private fun photoBack(code: Int, result: Int, data: Intent?) {
        if (result != RESULT_OK) return
        val name = (if (code == 20) keepPhoto { Files.shot(this).inputStream() } else data?.data?.let { uri -> keepPhoto { contentResolver.openInputStream(uri)!! } }) ?: return
        if (photoFor.startsWith("story:")) edit(photoFor.substringAfter(':')) { it.copy(photo = name) }
        else { draft = draft?.copy(photo = name); typed = null; render() }
    }

    /** Only when it changes: a screen reader reads a polite line out again each time it is set. */
    private fun TextView.say(t: String) { if (text.toString() != t) text = t }

    private fun toast(t: String) = android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_LONG).show()

    private companion object { const val DIM = 25_000L }
}
