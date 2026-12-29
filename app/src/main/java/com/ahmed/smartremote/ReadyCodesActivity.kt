package com.ahmed.smartremote

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.hardware.ConsumerIrManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject

class ReadyCodesActivity : Activity() {

    private lateinit var ir: ConsumerIrManager
    private val prefs by lazy { getSharedPreferences("codes", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())

    private val bgOuter = 0xFF0B0C10.toInt()
    private val bodyTop = 0xFF1A1D24.toInt()
    private val bodyBottom = 0xFF23272F.toInt()
    private val btnBg = 0xFF1E222B.toInt()
    private val btnPressed = 0xFF2C3240.toInt()
    private val strokeCol = 0xFF2A2F3A.toInt()
    private val textMain = 0xFFECEFF4.toInt()
    private val accent = 0xFF2563EB.toInt()

    private class Dev(val brand: String, val model: String, val cat: String, val buttons: MutableMap<String, IntArray>, val nec: IntArray?, val pinned: Boolean)

    private val all = ArrayList<Dev>()
    private val powerOrder = ArrayList<Int>()
    private var scanning = false
    private var scanIdx = 0
    private var scanFunc: Int? = null
    private var scanDev: Dev? = null
    private val shown = ArrayList<Dev>()
    private var filter = "stb"
    private var index = 0
    private var running = false

    private lateinit var status: TextView
    private lateinit var adapter: ArrayAdapter<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ir = getSystemService(CONSUMER_IR_SERVICE) as ConsumerIrManager
        load()

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgOuter)
            setPadding(dp(12), dp(14), dp(12), dp(12))
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(bodyTop, bodyBottom)).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), strokeCol)
            }
            setPadding(dp(14), dp(14), dp(14), dp(12))
        }

        head.addView(TextView(this).apply {
            text = "أكواد جاهزة"
            setTextColor(textMain)
            textSize = 18f
            gravity = Gravity.CENTER
        })
        head.addView(TextView(this).apply {
            text = "irdb + Flipper-IRDB + Prifix — ${all.size} جهاز"
            setTextColor(0xFF6B7280.toInt())
            textSize = 11f
            gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, dp(10))
        })

        status = TextView(this).apply {
            text = "دوس على جهاز يبعت POWER، وضغطة مطوّلة تطبّقه."
            setTextColor(0xFF93C5FD.toInt())
            textSize = 12.5f
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(8))
        }
        head.addView(status)

        // filters
        val fRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        fRow.addView(small("ريسيفر/ست بوكس", btnBg, textMain) { setFilter("stb") }, LinearLayout.LayoutParams(0, dp(40), 1f))
        fRow.addView(space(dp(5)))
        fRow.addView(small("AV", btnBg, textMain) { setFilter("av") }, LinearLayout.LayoutParams(dp(52), dp(40)))
        fRow.addView(space(dp(5)))
        fRow.addView(small("TV", btnBg, textMain) { setFilter("tv") }, LinearLayout.LayoutParams(dp(52), dp(40)))
        fRow.addView(space(dp(5)))
        fRow.addView(small("الكل", btnBg, textMain) { setFilter("all") }, LinearLayout.LayoutParams(dp(58), dp(40)))
        head.addView(fRow)
        head.addView(dpSpacer(6))

        // actions
        val aRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        aRow.addView(small("جرّب الكل", accent, Color.WHITE) { startAll() }, LinearLayout.LayoutParams(0, dp(44), 1f))
        aRow.addView(space(dp(5)))
        aRow.addView(small("وقّف", 0xFFE5484D.toInt(), Color.WHITE) { stopAll() }, LinearLayout.LayoutParams(dp(64), dp(44)))
        aRow.addView(space(dp(5)))
        aRow.addView(small("السابق", btnBg, textMain) { prev() }, LinearLayout.LayoutParams(dp(64), dp(44)))
        aRow.addView(space(dp(5)))
        aRow.addView(small("اشتغل", 0xFF30A46C.toInt(), Color.WHITE) { applyCurrent() }, LinearLayout.LayoutParams(dp(66), dp(44)))
        aRow.addView(space(dp(5)))
        aRow.addView(small("افحص الأوامر", 0xFF4C3A8A.toInt(), Color.WHITE) { scanCommands() }, LinearLayout.LayoutParams(dp(96), dp(44)))
        head.addView(aRow)
        head.addView(dpSpacer(6))
        val bRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        bRow.addView(small("أجهزة شبهه", 0xFF1F3A5F.toInt(), 0xFF93C5FD.toInt()) { similarForCurrent() }, LinearLayout.LayoutParams(0, dp(40), 1f))
        bRow.addView(space(dp(6)))
        bRow.addView(small("مسح كل الأكواد", 0xFF3A1E22.toInt(), 0xFFFF8A8A.toInt()) { clearAll() }, LinearLayout.LayoutParams(0, dp(40), 1f))
        head.addView(bRow)

        outer.addView(head)

        val list = ListView(this).apply {
            divider = null
            dividerHeight = 0
            setBackgroundColor(bgOuter)
            setPadding(0, dp(6), 0, 0)
        }
        adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, ArrayList<String>()) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = TextView(context)
                tv.text = getItem(position)
                tv.setTextColor(textMain)
                tv.textSize = 13f
                tv.setPadding(dp(14), dp(11), dp(14), dp(11))
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(0xFF15181E.toInt())
                    setStroke(dp(1), strokeCol)
                }
                val holder = android.widget.FrameLayout(context)
                holder.setPadding(dp(2), dp(3), dp(2), dp(3))
                holder.addView(tv, android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
                ))
                holder.layoutParams = android.widget.AbsListView.LayoutParams(
                    android.widget.AbsListView.LayoutParams.MATCH_PARENT,
                    android.widget.AbsListView.LayoutParams.WRAP_CONTENT
                )
                return holder
            }
        }
        list.adapter = adapter
        list.setOnItemClickListener { _, _, pos, _ ->
            val d = shown.getOrNull(pos) ?: return@setOnItemClickListener
            index = pos
            sendPower(d)
            status.text = "${pos + 1}/${shown.size} — ${d.brand} ${d.model}"
        }
        list.setOnItemLongClickListener { _, _, pos, _ ->
            val d = shown.getOrNull(pos) ?: return@setOnItemLongClickListener true
            index = pos
            applyDevice(d)
            true
        }
        outer.addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(outer)
        setFilter("stb")
    }

    // ---------- data ----------

    private fun load() {
        try {
            val text = assets.open("ir_codes.json").bufferedReader().use { it.readText() }
            val root = JSONObject(text)
            val po = root.optJSONArray("power_order")
            if (po != null) for (i in 0 until po.length()) powerOrder.add(po.getInt(i))
            val arr = root.getJSONArray("devices")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val btns = mutableMapOf<String, IntArray>()
                val bo = o.getJSONObject("buttons")
                bo.keys().forEach { k ->
                    val ja = bo.getJSONArray(k)
                    val ints = IntArray(ja.length()) { ja.getInt(it) }
                    btns[k] = ints
                }
                val na = o.optJSONArray("nec")
                val nec = if (na != null && na.length() == 2) intArrayOf(na.getInt(0), na.getInt(1)) else null
                all.add(Dev(o.getString("brand"), o.getString("model"), o.getString("cat"), btns, nec, o.optBoolean("pinned", false)))
            }
        } catch (e: Exception) {
            toast("مشكلة في قراءة الأكواد: ${e.message}")
        }
    }

    private fun setFilter(f: String) {
        stopAll()
        filter = f
        shown.clear()
        all.forEach { if (f == "all" || it.cat == f) shown.add(it) }
        adapter.clear()
        shown.forEachIndexed { i, d ->
            val addrTxt = d.nec?.let { "  ·  0x%02X/0x%02X".format(it[0], it[1]) } ?: ""
            val star = if (d.pinned) "★ " else ""
            adapter.add("$star${i + 1}. ${d.brand} — ${d.model}$addrTxt  ·  ${d.buttons.size} زرار")
        }
        adapter.notifyDataSetChanged()
        index = 0
        status.text = "${shown.size} جهاز — دوس على جهاز يبعت POWER، وضغطة مطوّلة تطبّقه."
    }

    // ---------- actions ----------

    private fun startAll() {
        if (shown.isEmpty()) return
        stopAll()
        index = 0
        running = true
        handler.post(tick)
    }

    private fun stopAll() {
        running = false
        scanning = false
        handler.removeCallbacksAndMessages(null)
    }

    private fun scanCommands() {
        val d = shown.getOrNull(index) ?: shown.getOrNull(index - 1)
        if (d == null) { toast("اختار جهاز الأول"); return }
        if (d.nec == null) { toast("الجهاز ده مش NEC — الفحص مش هينفع"); return }
        stopAll()
        scanDev = d
        scanIdx = 0
        scanning = true
        handler.post(scanTick)
    }

    private val scanTick = object : Runnable {
        override fun run() {
            if (!scanning) return
            val d = scanDev ?: return
            val order = if (powerOrder.isEmpty()) (0..255).toList() else powerOrder
            if (scanIdx >= order.size) {
                scanning = false
                status.text = "خلصت الـ256 أمر على العنوان ${"%02X".format(d.nec!![0])}"
                return
            }
            val f = order[scanIdx]
            scanFunc = f
            val arr = intArrayOf(38000) + necPattern(d.nec!![0], d.nec!![1], f).toList().toIntArray()
            send(arr)
            status.text = "بيجرّب function 0x${"%02X".format(f)} (${scanIdx + 1}/${order.size}) — ${d.brand} ${d.model}\nلما تلاقي الباور دوس «اشتغل»"
            scanIdx++
            handler.postDelayed(this, 500)
        }
    }

    private fun necPattern(dev: Int, sub: Int, fn: Int): IntArray {
        val b = intArrayOf(dev and 0xFF, sub and 0xFF, fn and 0xFF, (fn xor 0xFF) and 0xFF)
        val out = ArrayList<Int>()
        out.add(9000); out.add(4500)
        for (byte in b) for (i in 0 until 8) { out.add(560); out.add(if ((byte shr i) and 1 == 1) 1690 else 560) }
        out.add(560)
        return out.toIntArray()
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!running || index >= shown.size) {
                running = false
                if (index >= shown.size) status.text = "خلصت الليستة (${shown.size} جهاز) — مفيش جهاز استجاب؟ جرّب فلتر تاني أو البحث اليدوي."
                return
            }
            val d = shown[index]
            sendPower(d)
            status.text = "بيجرّب ${index + 1}/${shown.size} — ${d.brand} ${d.model}"
            index++
            handler.postDelayed(this, 1200)
        }
    }

    private fun prev() {
        stopAll()
        if (index > 0) index--
        val d = shown.getOrNull(index) ?: return
        status.text = "${index + 1}/${shown.size} — ${d.brand} ${d.model}"
        sendPower(d)
    }

    private fun applyCurrent() {
        val d = shown.getOrNull(index) ?: shown.getOrNull(index - 1) ?: return
        val f = if (scanning) scanFunc else null
        applyDevice(d, f)
        stopAll()
    }

    private fun applyDevice(d: Dev, powerOverride: Int? = null) {
        val map = mapOf(
            "power" to "POWER", "mute" to "MUTE",
            "0" to "0", "1" to "1", "2" to "2", "3" to "3", "4" to "4",
            "5" to "5", "6" to "6", "7" to "7", "8" to "8", "9" to "9",
            "up" to "UP", "down" to "DOWN", "left" to "LEFT", "right" to "RIGHT", "ok" to "OK",
            "menu" to "MENU", "exit" to "EXIT", "info" to "INFO", "back" to "BACK",
            "vol+" to "VOL +", "vol-" to "VOL −", "ch+" to "CH +", "ch-" to "CH −",
            "red" to "RED", "green" to "GREEN", "yellow" to "YELLOW", "blue" to "BLUE",
            "recall" to "RECALL", "sat" to "SAT", "epg" to "EPG", "fav" to "FAV",
            "tv/radio" to "TV/RD", "zoom" to "ZOOM", "audio" to "AUDIO", "sub" to "SUB",
            "play" to "PLAY", "stop" to "STOP", "pause" to "PAUSE", "rec" to "REC",
            "rew" to "REW", "fwd" to "FWD", "prev" to "PREV", "next" to "NEXT", "find" to "FIND"
        )
        val ed = prefs.edit()
        var applied = 0
        map.forEach { (k, label) ->
            val arr = d.buttons[k] ?: return@forEach
            if (arr.size < 5) return@forEach
            ed.putString(label, encode(arr))
            applied++
        }
        if (d.nec != null) {
            ed.putInt("addr", d.nec[0])
            ed.putInt("sub", d.nec[1])
        }
        if (powerOverride != null && d.nec != null) {
            val arr = intArrayOf(38000) + necPattern(d.nec[0], d.nec[1], powerOverride).toList().toIntArray()
            ed.putString("POWER", encode(arr))
            ed.putString("last", encode(arr))
            applied++
        } else {
            d.buttons["power"]?.let { ed.putString("last", encode(it)) }
        }
        ed.apply()
        status.text = "اتطبّق ${d.brand} ${d.model} — $applied زرار"
        toast("اتحفظ: ${d.brand} ${d.model}")
        if (powerOverride == null) showSimilar(d)
    }

    private fun encode(arr: IntArray): String {
        val freq = arr[0]
        val sb = StringBuilder()
        sb.append(freq).append(':')
        for (i in 1 until arr.size) {
            if (i > 1) sb.append(',')
            sb.append(arr[i])
        }
        return sb.toString()
    }

    private fun similarForCurrent() {
        val d = shown.getOrNull(index) ?: shown.getOrNull(index - 1)
        if (d == null) { toast("اختار جهاز الأول"); return }
        showSimilar(d)
    }

    private fun showSimilar(d: Dev) {
        val addr = d.nec
        val sims = LinkedHashSet<Dev>()
        all.filter { it.pinned && it !== d }.forEach { sims.add(it) }
        if (addr != null) {
            all.filter { it.nec != null && it.nec!![0] == addr[0] && it.nec!![1] == addr[1] && it !== d }
                .forEach { sims.add(it) }
        }
        if (sims.isEmpty()) {
            toast("مفيش أجهزة تانية بنفس العنوان")
            return
        }

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(12), dp(14), dp(8))
        }
        box.addView(TextView(this).apply {
            text = "أجهزة شبهه (${sims.size})"
            setTextColor(textMain)
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
        })
        val dlg = android.app.AlertDialog.Builder(this).setView(ScrollView(this).apply { addView(box) }).create()
        sims.forEach { cand ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                setPadding(0, dp(3), 0, dp(3))
            }
            val addrTxt = cand.nec?.let { " 0x%02X".format(it[0]) } ?: ""
            val name = TextView(this).apply {
                text = (if (cand.pinned) "★ " else "") + "${cand.brand} — ${cand.model}$addrTxt (${cand.buttons.size})"
                setTextColor(textMain)
                textSize = 13f
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(name, LinearLayout.LayoutParams(0, dp(42), 1f))
            row.addView(small("جرّب الماب كامل", 0xFF17322A.toInt(), 0xFF6EE7B7.toInt()) {
                applyDevice(cand)
                dlg.dismiss()
            }, LinearLayout.LayoutParams(dp(112), dp(42)))
            box.addView(row)
        }
        box.addView(small("قفل", btnBg, textMain) { dlg.dismiss() }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(40)).apply { topMargin = dp(8) })
        dlg.setOnShowListener {
            dlg.window?.setBackgroundDrawable(GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(0xFF1A1D24.toInt())
                setStroke(dp(1), strokeCol)
            })
        }
        dlg.show()
    }

    private fun clearAll() {
        stopAll()
        prefs.edit().clear().apply()
        status.text = "اتمسحت كل الأكواد"
        toast("اتمسحت كل الأكواد")
    }

    // ---------- ir ----------

    private fun sendPower(d: Dev) {
        val arr = d.buttons["power"] ?: return
        send(arr)
    }

    private fun send(arr: IntArray) {
        if (arr.size < 5) return
        if (!ir.hasIrEmitter()) {
            toast("مفيش IR في الموبايل")
            return
        }
        val freq = arr[0]
        val pat = IntArray(arr.size - 1) { arr[it + 1] }
        try {
            ir.transmit(freq, pat)
        } catch (e: Exception) {
            toast("الارسال فشل: ${e.message}")
        }
    }

    // ---------- ui ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun dpSpacer(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }

    private fun space(w: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(w), 1) }

    private fun bgDrawable(normal: Int, pressed: Int, radiusDp: Int): StateListDrawable {
        fun one(c: Int) = GradientDrawable().apply {
            cornerRadius = dp(radiusDp).toFloat()
            setColor(c)
            setStroke(dp(1), strokeCol)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), one(pressed))
            addState(intArrayOf(), one(normal))
        }
    }

    private fun small(label: String, normal: Int, fg: Int, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(fg)
            textSize = 12f
            background = bgDrawable(normal, if (normal == btnBg) btnPressed else normal, 12)
            stateListAnimator = null
            minHeight = 0
            minWidth = 0
            setPadding(dp(3), 0, dp(3), 0)
            setOnClickListener { it.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP); onClick() }
            setOnTouchListener { v, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(70).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
                }
                false
            }
        }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
