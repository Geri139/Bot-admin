package hu.vasvaralja.botadmin

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Html
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private val BG = Color.parseColor("#0B1020")
    private val CARD = Color.parseColor("#151B30")
    private val ACC = Color.parseColor("#5865F2")
    private val MUTED = Color.parseColor("#9AA3B8")

    private lateinit var prefs: SharedPreferences
    private var botok = JSONArray()
    private var bot: String? = null
    private var gid: String? = null
    private var ful: String = ""
    private var nav = JSONArray()
    private var navKey = ""

    private var serverSpinner: Spinner? = null
    private var pageSpinner: Spinner? = null
    private var botBar: LinearLayout? = null
    private var content: LinearLayout? = null
    private var dialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("botadmin", Context.MODE_PRIVATE)
        showLogin("", true)
    }

    // ---------- segédek ----------
    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()
    private fun ui(f: () -> Unit) { runOnUiThread { if (!isFinishing) f() } }
    private fun bg(f: () -> Unit) {
        thread {
            try { f() } catch (e: Exception) { ui { toast("❌ " + (e.message ?: "hálózati hiba")) } }
        }
    }
    private fun toast(t: String) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show() }

    private fun md(t: String?): CharSequence {
        var s = (t ?: "").replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        s = s.replace(Regex("```(?:\\w*\\n)?([\\s\\S]*?)```"), "<tt>$1</tt>")
        s = s.replace(Regex("`([^`\\n]+)`"), "<tt>$1</tt>")
        s = s.replace(Regex("\\*\\*([^*]+)\\*\\*"), "<b>$1</b>")
        s = s.replace(Regex("(^|[^*])\\*([^*\\n]+)\\*"), "$1<i>$2</i>")
        s = s.replace(Regex("__([^_]+)__"), "<u>$1</u>")
        s = s.replace(Regex("~~([^~]+)~~"), "<s>$1</s>")
        s = s.replace("\n", "<br>")
        return Html.fromHtml(s, Html.FROM_HTML_MODE_COMPACT)
    }

    private fun tv(text: CharSequence, size: Float = 15f, bold: Boolean = false, color: Int = Color.WHITE): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(null, Typeface.BOLD)
        return t
    }

    private fun box(color: Int = CARD, radius: Int = 14, stroke: Int = 0): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(radius).toFloat()
        if (stroke != 0) g.setStroke(dp(2), stroke)
        return g
    }

    private fun card(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.background = box()
        l.setPadding(dp(14), dp(12), dp(14), dp(12))
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.setMargins(0, 0, 0, dp(10))
        l.layoutParams = lp
        return l
    }

    private fun btn(text: String, color: Int = ACC, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = text
        b.isAllCaps = false
        b.setTextColor(Color.WHITE)
        b.background = box(color, 10)
        b.setOnClickListener { onClick() }
        return b
    }

    private fun edit(hint: String, pass: Boolean = false, value: String = ""): EditText {
        val e = EditText(this)
        e.hint = hint
        e.setText(value)
        e.setTextColor(Color.WHITE)
        e.setHintTextColor(MUTED)
        e.inputType = if (pass) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_CLASS_TEXT
        return e
    }

    private fun spinner(items: List<String>, selected: Int, onPick: (Int) -> Unit): Spinner {
        val s = Spinner(this)
        s.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)
        s.setSelection(selected, false)
        var cur = selected
        s.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                if (pos != cur) { cur = pos; onPick(pos) }
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        return s
    }

    private fun full(v: View, bottom: Int = 8): View {
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.setMargins(0, 0, 0, dp(bottom))
        v.layoutParams = lp
        return v
    }

    private fun jlist(a: JSONArray?): List<JSONObject> {
        val r = ArrayList<JSONObject>()
        if (a != null) for (i in 0 until a.length()) a.optJSONObject(i)?.let { r.add(it) }
        return r
    }

    // ---------- belépés ----------
    private fun showLogin(err: String, auto: Boolean) {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.setBackgroundColor(BG)
        l.gravity = Gravity.CENTER
        l.setPadding(dp(24), dp(24), dp(24), dp(24))
        l.addView(tv("🛠️ Bot admin", 28f, true))
        l.addView(full(tv("Add meg a bot webcímét és az admin kulcsot (STATUS_KULCS).", 14f, false, MUTED), 16))
        val url = edit("Webcím", false, prefs.getString("url", "https://azure-skunk.hostedbyfps.com") ?: "")
        url.inputType = InputType.TYPE_TEXT_VARIATION_URI
        val key = edit("Admin kulcs", true, prefs.getString("key", "") ?: "")
        l.addView(full(url)); l.addView(full(key, 14))
        l.addView(full(btn("Belépés") { doLogin(url.text.toString(), key.text.toString()) }))
        l.addView(tv(err, 14f, false, Color.parseColor("#FF6B6B")))
        setContentView(l)
        if (auto && url.text.isNotBlank() && key.text.isNotBlank()) doLogin(url.text.toString(), key.text.toString())
    }

    private fun doLogin(url: String, key: String) {
        Api.base = url.trim()
        Api.clearCookies()
        bg {
            val j = Api.call("/admin/api/login", JSONObject().put("kulcs", key))
            ui {
                if (j.optBoolean("ok")) {
                    prefs.edit().putString("url", url.trim()).putString("key", key).apply()
                    loadBots()
                } else showLogin(j.optString("hiba", "Nem sikerült belépni"), false)
            }
        }
    }

    private fun loadBots() {
        bg {
            val j = Api.call("/admin/api/boti")
            ui {
                if (j.optInt("_k") == 401) { showLogin("A munkamenet lejárt, lépj be újra.", false); return@ui }
                botok = j.optJSONArray("botok") ?: JSONArray()
                val saved = prefs.getString("bot", null)
                val ids = jlist(botok).map { it.optString("id") }
                bot = if (saved != null && ids.contains(saved)) saved else ids.firstOrNull()
                gid = null; ful = ""; navKey = ""
                showMain()
            }
        }
    }

    private fun botObj(): JSONObject? = jlist(botok).firstOrNull { it.optString("id") == bot }

    // ---------- fő képernyő ----------
    private fun showMain() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(BG)
        root.setPadding(dp(12), dp(36), dp(12), dp(8))

        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.addView(tv("🛠️", 22f))
        val bb = LinearLayout(this)
        bb.orientation = LinearLayout.HORIZONTAL
        botBar = bb
        val hs = android.widget.HorizontalScrollView(this)
        hs.addView(bb)
        top.addView(hs, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(btn("⟳", Color.parseColor("#2A3150")) { refresh() })
        top.addView(btn("⚙️", Color.parseColor("#2A3150")) { settings() })
        root.addView(full(top, 6))

        val sel = LinearLayout(this)
        sel.orientation = LinearLayout.HORIZONTAL
        sel.tag = "sel"
        root.addView(full(sel, 6))

        val sc = ScrollView(this)
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.setPadding(0, dp(4), 0, dp(24))
        sc.addView(c)
        content = c
        root.addView(sc, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        rebuildTop()
        afterServer()
    }

    private fun rebuildTop() {
        val bb = botBar ?: return
        bb.removeAllViews()
        for (b in jlist(botok)) {
            val id = b.optString("id")
            val on = id == bot
            val x = btn((if (b.optBoolean("ready")) "🟢 " else "🔴 ") + b.optString("nev", id), if (on) ACC else Color.parseColor("#2A3150")) { selectBot(id) }
            bb.addView(x)
        }
        val root = content?.parent?.parent as? LinearLayout ?: return
        val sel = root.findViewWithTag<LinearLayout>("sel") ?: return
        sel.removeAllViews()
        val servers = jlist(botObj()?.optJSONArray("szerverek"))
        val names = servers.map { it.optString("nev") }
        val idx = servers.indexOfFirst { it.optString("id") == gid }.coerceAtLeast(0)
        if (gid == null && servers.isNotEmpty()) gid = servers[0].optString("id")
        val s = spinner(if (names.isEmpty()) listOf("— nincs szerver —") else names, idx) { pos ->
            gid = servers[pos].optString("id"); ful = ""; navKey = ""
            afterServer()
        }
        serverSpinner = s
        sel.addView(s, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val p = Spinner(this)
        pageSpinner = p
        sel.addView(p, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    }

    private fun selectBot(id: String) {
        bot = id; gid = null; ful = ""; navKey = ""
        prefs.edit().putString("bot", id).apply()
        rebuildTop()
        afterServer()
    }

    private fun refresh() { navKey = ""; afterServer(ful) }

    private fun afterServer(goto: String = "") {
        val c = content ?: return
        if (gid == null) {
            c.removeAllViews()
            val k = card(); k.addView(tv("A bot egy szerveren sincs.")); c.addView(k)
            return
        }
        loadNav {
            rebuildPageSpinner()
            goPage(goto)
        }
    }

    private fun loadNav(done: () -> Unit) {
        val key = "$bot/$gid"
        if (navKey == key) { done(); return }
        bg {
            val j = Api.call("/admin/api/oldal?bot=$bot&g=$gid&ful=frissites")
            ui {
                if (j.optInt("_k") == 401) { showLogin("A munkamenet lejárt.", true); return@ui }
                val n = JSONArray()
                val rows = j.optJSONObject("oldal")?.optJSONArray("rows")
                if (rows != null) for (r in jlist2(rows)) for (cc in jlist(r)) if (cc.optString("id") == "pnl_be_tab") {
                    val o = cc.optJSONArray("opts"); if (o != null) for (i in 0 until o.length()) n.put(o.get(i))
                }
                nav = n; navKey = key
                done()
            }
        }
    }

    private fun jlist2(a: JSONArray): List<JSONArray> {
        val r = ArrayList<JSONArray>()
        for (i in 0 until a.length()) a.optJSONArray(i)?.let { r.add(it) }
        return r
    }

    private val pageVals = ArrayList<String>()

    private fun rebuildPageSpinner() {
        val old = pageSpinner ?: return
        val parent = old.parent as? LinearLayout ?: return
        val items = ArrayList<String>(); pageVals.clear()
        items.add("🏠 Áttekintés"); pageVals.add("")
        if (botObj()?.optBoolean("parancsok") == true) { items.add("📌 Panelek kirakása"); pageVals.add("_panel") }
        for (o in jlist(nav)) {
            val e = o.optString("e")
            items.add((if (e.isNotEmpty()) "$e " else "") + o.optString("l")); pageVals.add(o.optString("v"))
        }
        val idx = pageVals.indexOf(ful).coerceAtLeast(0)
        val s = spinner(items, idx) { pos -> goPage(pageVals[pos]) }
        val i = parent.indexOfChild(old)
        parent.removeViewAt(i)
        parent.addView(s, i, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        pageSpinner = s
    }

    private fun setPageSpinner(v: String) {
        val i = pageVals.indexOf(v)
        if (i >= 0) rebuildPageSpinnerTo(i)
    }

    private fun rebuildPageSpinnerTo(i: Int) {
        val old = pageSpinner ?: return
        if (old.selectedItemPosition == i) return
        val parent = old.parent as? LinearLayout ?: return
        val items = (0 until old.adapter.count).map { old.adapter.getItem(it).toString() }
        val s = spinner(items, i) { pos -> goPage(pageVals[pos]) }
        val at = parent.indexOfChild(old)
        parent.removeViewAt(at)
        parent.addView(s, at, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        pageSpinner = s
    }

    private fun goPage(v: String) {
        ful = v
        when (v) {
            "" -> overview()
            "_panel" -> panels()
            else -> loadPage(v)
        }
    }

    // ---------- áttekintés ----------
    private fun overview() {
        val c = content ?: return
        c.removeAllViews()
        val b = botObj() ?: return
        val k = card()
        k.addView(tv((if (b.optBoolean("ready")) "🟢 " else "🔴 ") + b.optString("nev"), 20f, true))
        val ping = if (b.isNull("ping")) "—" else b.optInt("ping").toString() + " ms"
        k.addView(tv("Üzemmód: ${b.optString("id")} • késleltetés: $ping\nVerzió: ${b.optString("verzio")} • szerverek: ${b.optJSONArray("szerverek")?.length() ?: 0}", 14f, false, MUTED))
        c.addView(k)
        val k2 = card()
        k2.addView(tv("Itt aktív a bot", 17f, true))
        for (g in jlist(b.optJSONArray("szerverek"))) {
            val r = LinearLayout(this)
            r.orientation = LinearLayout.VERTICAL
            r.background = box(Color.parseColor("#1D2540"), 10)
            r.setPadding(dp(12), dp(10), dp(12), dp(10))
            r.addView(tv((if (g.optString("id") == gid) "✅ " else "") + g.optString("nev"), 15f, true))
            r.addView(tv("${g.optInt("tagok")} tag", 13f, false, MUTED))
            r.setOnClickListener { gid = g.optString("id"); ful = ""; navKey = ""; rebuildTop(); afterServer() }
            k2.addView(full(r, 6).also { it.setPadding(dp(12), dp(10), dp(12), dp(10)) })
        }
        c.addView(k2)
        val k3 = card()
        k3.addView(tv("Gyors elérés", 17f, true))
        for ((cim, f) in listOf("👋 Üdvözlő" to "udv", "🏦 Bank" to "bank", "🛒 Bolt" to "bolt", "🤖 AI" to "ai", "📣 Frissítés / konzol" to "frissites")) {
            k3.addView(full(btn(cim, Color.parseColor("#2A3150")) { setPageSpinner(f); goPage(f) }))
        }
        c.addView(k3)
    }

    // ---------- panelek kirakása ----------
    private fun panels() {
        val c = content ?: return
        c.removeAllViews()
        val k = card()
        k.addView(tv("📌 Panelek kirakása", 18f, true))
        k.addView(full(tv("Válaszd ki a panelt és a csatornát – a bot kirakja a gombos üzenetet.", 13f, false, MUTED)))
        c.addView(k)
        val names = listOf("Szolgálat panel", "Garázs", "Letartóztatás", "Frakció ticket", "Hitelesítés", "TGF")
        val keys = listOf("szolgalat", "garazs", "letartoztatas", "ticket", "hitelesites", "tgf")
        bg {
            val j = Api.call("/admin/api/lista?bot=$bot&g=$gid&mit=csat")
            ui {
                val all = jlist(j.optJSONArray("lista"))
                val tx = all.filter { it.optInt("tip") == 0 }
                val kt = all.filter { it.optInt("tip") == 4 }
                fun label(o: JSONObject) = (if (o.optString("kat").isNotEmpty()) o.optString("kat") + " › " else "") + o.optString("nev")
                var p = 0; var ch = -1; var x1 = -1; var x2 = -1
                val extra = LinearLayout(this); extra.orientation = LinearLayout.VERTICAL
                fun extras() {
                    extra.removeAllViews(); x1 = -1; x2 = -1
                    val n = keys[p]
                    if (n == "ticket") {
                        extra.addView(full(tv("Kategória a ticketeknek", 13f, false, MUTED), 2))
                        extra.addView(full(spinner(listOf("Válassz…") + kt.map { label(it) }, 0) { x1 = it - 1 }))
                        extra.addView(full(tv("Log csatorna", 13f, false, MUTED), 2))
                        extra.addView(full(spinner(listOf("Válassz…") + tx.map { label(it) }, 0) { x2 = it - 1 }))
                    }
                    if (n == "tgf") {
                        extra.addView(full(tv("Elbírálás csatorna", 13f, false, MUTED), 2))
                        extra.addView(full(spinner(listOf("Válassz…") + tx.map { label(it) }, 0) { x1 = it - 1 }))
                    }
                }
                val kk = card()
                kk.addView(full(spinner(names, 0) { p = it; extras() }))
                kk.addView(full(tv("Csatorna, ahová kirakja", 13f, false, MUTED), 2))
                kk.addView(full(spinner(listOf("Válassz…") + tx.map { label(it) }, 0) { ch = it - 1 }))
                kk.addView(extra)
                kk.addView(btn("Kirakás") {
                    if (ch < 0) { toast("Válassz csatornát"); return@btn }
                    val opt = JSONObject()
                    val n = keys[p]
                    if (n == "ticket") { if (x1 < 0 || x2 < 0) { toast("Válassz kategóriát és log csatornát"); return@btn }; opt.put("kategoria", kt[x1].optString("id")).put("log_csatorna", tx[x2].optString("id")) }
                    if (n == "tgf") { if (x1 < 0) { toast("Válassz csatornát"); return@btn }; opt.put("csatorna", tx[x1].optString("id")) }
                    toast("⏳ Kirakás…")
                    bg {
                        val r = Api.call("/admin/api/parancs", JSONObject().put("bot", bot).put("g", gid).put("nev", n).put("csat", tx[ch].optString("id")).put("opt", opt))
                        ui { toast(if (r.optBoolean("ok")) (if (r.optBoolean("siker")) "✅ " else "⚠️ ") + r.optString("uzenet") else "❌ " + r.optString("hiba", "Hiba")) }
                    }
                })
                extras()
                c.addView(kk)
            }
        }
    }

    // ---------- Discord-oldal (embed + komponensek) ----------
    private fun loadPage(f: String) {
        val c = content ?: return
        c.removeAllViews()
        c.addView(tv("⏳ Betöltés…", 15f, false, MUTED))
        bg {
            val j = Api.call("/admin/api/oldal?bot=$bot&g=$gid&ful=" + Uri.encode(f))
            ui {
                if (j.optInt("_k") == 401) { showLogin("A munkamenet lejárt.", true); return@ui }
                c.removeAllViews()
                if (!j.optBoolean("ok")) { val k = card(); k.addView(tv(j.optString("hiba", "Hiba"), 15f, false, Color.parseColor("#FF6B6B"))); c.addView(k); return@ui }
                renderPage(j.getJSONObject("oldal"), c, true)
            }
        }
    }

    private fun hasNav(o: JSONObject): Boolean {
        val rows = o.optJSONArray("rows") ?: return false
        for (r in jlist2(rows)) for (cc in jlist(r)) if (cc.optString("id") == "pnl_be_tab") return true
        return false
    }

    private fun renderPage(o: JSONObject, target: LinearLayout, skipNav: Boolean) {
        val content = o.optString("content")
        if (content.isNotEmpty()) { val k = card(); k.addView(tv(md(content))); target.addView(k) }
        for (e in jlist(o.optJSONArray("embeds"))) target.addView(embed(e))
        val rows = o.optJSONArray("rows") ?: JSONArray()
        for (r in jlist2(rows)) {
            val comps = jlist(r)
            if (skipNav && comps.any { it.optString("id") == "pnl_be_tab" }) continue
            val btns = comps.filter { it.optInt("t") == 2 }
            if (btns.isNotEmpty()) {
                var line: LinearLayout? = null
                for ((i, b) in btns.withIndex()) {
                    if (i % 2 == 0) { line = LinearLayout(this); line.orientation = LinearLayout.HORIZONTAL; target.addView(full(line, 6)) }
                    val e = b.optString("emoji")
                    val label = (if (e.isNotEmpty()) "$e " else "") + b.optString("label")
                    val col = when (b.optInt("style")) { 2 -> Color.parseColor("#4F545C"); 3 -> Color.parseColor("#248046"); 4 -> Color.parseColor("#DA373C"); else -> ACC }
                    val x = btn(label, col) {
                        if (b.optString("url").isNotEmpty()) startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(b.optString("url"))))
                        else kattint(JSONObject().put("tip", "button").put("customId", b.optString("id")))
                    }
                    x.isEnabled = !b.optBoolean("disabled")
                    val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    lp.setMargins(dp(3), 0, dp(3), 0)
                    line!!.addView(x, lp)
                }
            }
            for (cc in comps) if (cc.optInt("t") != 2) target.addView(full(select(cc), 8))
        }
    }

    private fun embed(e: JSONObject): View {
        val wrap = LinearLayout(this)
        wrap.orientation = LinearLayout.HORIZONTAL
        val col = e.optInt("color", 0)
        val bar = View(this)
        bar.setBackgroundColor(if (col == 0) ACC else (0xFF000000.toInt() or col))
        wrap.addView(bar, LinearLayout.LayoutParams(dp(4), ViewGroup.LayoutParams.MATCH_PARENT))
        val body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        body.setBackgroundColor(CARD)
        body.setPadding(dp(12), dp(10), dp(12), dp(10))
        if (e.optString("title").isNotEmpty()) body.addView(tv(md(e.optString("title")), 17f, true))
        if (e.optString("description").isNotEmpty()) body.addView(tv(md(e.optString("description")), 14f))
        for (f in jlist(e.optJSONArray("fields"))) {
            body.addView(tv(md(f.optString("name")), 14f, true).also { it.setPadding(0, dp(8), 0, 0) })
            body.addView(tv(md(f.optString("value")), 14f, false, Color.parseColor("#D0D5E2")))
        }
        if (e.optString("footer").isNotEmpty()) body.addView(tv(md(e.optString("footer")), 12f, false, MUTED).also { it.setPadding(0, dp(8), 0, 0) })
        wrap.addView(body, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.setMargins(0, 0, 0, dp(10))
        wrap.layoutParams = lp
        return wrap
    }

    private fun select(c: JSONObject): View {
        val id = c.optString("id")
        val ph = c.optString("ph").ifEmpty { "Válassz…" }
        when (c.optInt("t")) {
            3 -> {
                val opts = jlist(c.optJSONArray("opts"))
                val labels = opts.map { (if (it.optString("e").isNotEmpty()) it.optString("e") + " " else "") + it.optString("l") + (if (it.optString("d").isNotEmpty()) " — " + it.optString("d") else "") }
                if (c.optInt("max", 1) > 1) {
                    return btn("☑️ $ph") {
                        val checked = BooleanArray(opts.size) { opts[it].optBoolean("def") }
                        AlertDialog.Builder(this).setTitle(ph)
                            .setMultiChoiceItems(labels.toTypedArray(), checked) { _, i, v -> checked[i] = v }
                            .setPositiveButton("Mentés") { _, _ ->
                                val vals = JSONArray(); for (i in opts.indices) if (checked[i]) vals.put(opts[i].optString("v"))
                                kattint(JSONObject().put("tip", "select").put("sub", "string").put("customId", id).put("values", vals))
                            }.setNegativeButton("Mégse", null).show()
                    }
                }
                val def = opts.firstOrNull { it.optBoolean("def") }
                val first = if (def != null) "✔ " + def.optString("l") else ph
                return spinner(listOf(first) + labels, 0) { pos ->
                    kattint(JSONObject().put("tip", "select").put("sub", "string").put("customId", id).put("values", JSONArray().put(opts[pos - 1].optString("v"))))
                }
            }
            8, 6 -> {
                val sub = if (c.optInt("t") == 8) "channel" else "role"
                val mit = if (c.optInt("t") == 8) "csat" else "rang"
                val ct = ArrayList<Int>(); c.optJSONArray("ct")?.let { for (i in 0 until it.length()) ct.add(it.optInt(i)) }
                val holder = LinearLayout(this)
                holder.orientation = LinearLayout.VERTICAL
                holder.addView(tv("⏳ $ph", 13f, false, MUTED))
                bg {
                    val j = Api.call("/admin/api/lista?bot=$bot&g=$gid&mit=$mit")
                    ui {
                        val lst = jlist(j.optJSONArray("lista")).filter { ct.isEmpty() || !it.has("tip") || ct.contains(it.optInt("tip")) }
                        holder.removeAllViews()
                        holder.addView(spinner(listOf(ph) + lst.map { (if (it.optString("kat").isNotEmpty()) it.optString("kat") + " › " else "") + it.optString("nev") }, 0) { pos ->
                            kattint(JSONObject().put("tip", "select").put("sub", sub).put("customId", id).put("values", JSONArray().put(lst[pos - 1].optString("id"))))
                        })
                    }
                }
                return holder
            }
            5 -> {
                val holder = LinearLayout(this)
                holder.orientation = LinearLayout.VERTICAL
                val e = edit(ph)
                holder.addView(e)
                val row = LinearLayout(this)
                row.orientation = LinearLayout.HORIZONTAL
                row.addView(btn("🔍 Keresés", Color.parseColor("#2A3150")) {
                    val q = e.text.toString()
                    bg {
                        val j = Api.call("/admin/api/lista?bot=$bot&g=$gid&mit=tag&q=" + Uri.encode(q))
                        ui {
                            val lst = jlist(j.optJSONArray("lista"))
                            if (lst.isEmpty()) { toast("Nincs találat"); return@ui }
                            AlertDialog.Builder(this).setTitle("Válassz tagot")
                                .setItems(lst.map { it.optString("nev") }.toTypedArray()) { _, i ->
                                    kattint(JSONObject().put("tip", "select").put("sub", "user").put("customId", id).put("values", JSONArray().put(lst[i].optString("id"))))
                                }.show()
                        }
                    }
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(btn("OK") {
                    val d = e.text.toString().replace(Regex("\\D"), "")
                    kattint(JSONObject().put("tip", "select").put("sub", "user").put("customId", id).put("values", JSONArray().put(d)))
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                holder.addView(row)
                return holder
            }
        }
        return View(this)
    }

    // ---------- kattintás kezelése ----------
    private fun kattint(b: JSONObject) {
        b.put("bot", bot); b.put("g", gid)
        toast("⏳ Küldés…")
        bg {
            val j = Api.call("/admin/api/kattint", b)
            ui { valasz(j) }
        }
    }

    private fun valasz(j: JSONObject) {
        if (j.optInt("_k") == 401) { showLogin("A munkamenet lejárt.", true); return }
        if (!j.optBoolean("ok")) { toast("❌ " + j.optString("hiba", "Hiba")); return }
        j.optJSONObject("modal")?.let { modal(it); return }
        if (j.optBoolean("nincs")) { toast("✅ Kész"); loadPage(ful); return }
        val o = j.optJSONObject("oldal") ?: return
        dialog?.dismiss(); dialog = null
        if (hasNav(o) || j.optString("mod") == "update") {
            val c = content ?: return
            c.removeAllViews()
            renderPage(o, c, true)
        } else {
            val sc = ScrollView(this)
            val l = LinearLayout(this); l.orientation = LinearLayout.VERTICAL; l.setPadding(dp(14), dp(14), dp(14), dp(14))
            sc.addView(l)
            renderPage(o, l, false)
            dialog = AlertDialog.Builder(this).setView(sc).setPositiveButton("Bezár", null)
                .setOnDismissListener { loadPage(ful) }.show()
        }
    }

    private fun modal(m: JSONObject) {
        val sc = ScrollView(this)
        val l = LinearLayout(this); l.orientation = LinearLayout.VERTICAL; l.setPadding(dp(18), dp(10), dp(18), dp(4))
        sc.addView(l)
        val inputs = ArrayList<Pair<String, EditText>>()
        for (f in jlist(m.optJSONArray("mezok"))) {
            l.addView(tv(f.optString("label") + if (f.optBoolean("kotelezo", true)) " *" else "", 13f, false, MUTED))
            val e = edit(f.optString("ph"), false, f.optString("ertek"))
            if (f.optBoolean("hosszu")) { e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE; e.minLines = 4; e.gravity = Gravity.TOP }
            l.addView(e)
            inputs.add(f.optString("id") to e)
        }
        AlertDialog.Builder(this).setTitle(m.optString("cim")).setView(sc)
            .setPositiveButton("Mentés") { _, _ ->
                val f = JSONObject(); for ((k, e) in inputs) f.put(k, e.text.toString())
                kattint(JSONObject().put("tip", "modal").put("customId", m.optString("id")).put("fields", f))
            }.setNegativeButton("Mégse", null).show()
    }

    // ---------- beállítások ----------
    private fun settings() {
        val l = LinearLayout(this); l.orientation = LinearLayout.VERTICAL; l.setPadding(dp(18), dp(10), dp(18), dp(4))
        val url = edit("Webcím", false, prefs.getString("url", "") ?: "")
        val key = edit("Admin kulcs", true, prefs.getString("key", "") ?: "")
        l.addView(tv("Webcím", 13f, false, MUTED)); l.addView(url)
        l.addView(tv("Admin kulcs", 13f, false, MUTED)); l.addView(key)
        l.addView(full(btn("📊 Állapot oldal megnyitása", Color.parseColor("#2A3150")) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Api.base.trim().trimEnd('/') + "/")))
        }).also { it.setPadding(0, dp(10), 0, 0) })
        l.addView(btn("Kilépés", Color.parseColor("#DA373C")) {
            bg { try { Api.call("/admin/api/logout", JSONObject()) } catch (e: Exception) {} }
            prefs.edit().remove("key").apply()
            showLogin("", false)
        })
        AlertDialog.Builder(this).setTitle("⚙️ Beállítások").setView(l)
            .setPositiveButton("Mentés és újrabelépés") { _, _ -> doLogin(url.text.toString(), key.text.toString()) }
            .setNegativeButton("Mégse", null).show()
    }
}
