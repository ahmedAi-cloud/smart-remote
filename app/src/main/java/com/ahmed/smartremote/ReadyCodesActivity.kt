package com.ahmed.smartremote

import android.app.Activity
import android.content.Intent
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
import android.widget.Button
import android.widget.LinearLayout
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
    private val textMuted = 0xFF9AA4B2.toInt()
    private val accent = 0xFF2563EB.toInt()

    private class Dev(var brand: String, var model: String, var addr: Int, var sub: Int, var buttons: MutableMap<String, Int>)

    private val devices = ArrayList<Dev>()
    private var index = 0
    private var running = false
    private lateinit var status: TextView
    private lateinit var body: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ir = getSystemService(CONSUMER_IR_SERVICE) as ConsumerIrManager
        loadDevices()

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgOuter)
            setPadding(dp(14), dp(18), dp(14), dp(24))
        }
        body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(bodyTop, bodyBottom)).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), strokeCol)
            }
            setPadding(dp(16), dp(16), dp(16), dp(18))
        }

        body.addView(TextView(this).apply {
            text = "أكواد جاهزة"
            setTextColor(textMain)
            textSize = 19f
            gravity = Gravity.CENTER
        })
        body.addView(TextView(this).apply {
            text = "قاعدة irdb — ${devices.size} جهاز ريسيفر NEC"
            setTextColor(0xFF6B7280.toInt())
            textSize = 11.5f
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(12))
        })

        status = TextView(this).apply {
            text = "اختار جهاز ودوس POWER، أو جرّب الكل."
            setTextColor(0xFF93C5FD.toInt())
            textSize = 13.5f
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(10))
        }
        body.addView(status)

        val ctrl1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        ctrl1.addView(small("جرّب الكل", accent, Color.WHITE) { startAll() }, weight())
        ctrl1.addView(space(dp(6)))
        ctrl1.addView(small("وقّف", 0xFFE5484D.toInt(), Color.WHITE) { stopAll() }, weight())
        ctrl1.addView(space(dp(6)))
        ctrl1.addView(small("السابق", btnBg, textMain) { prev() }, weight())
        body.addView(ctrl1)
        body.addView(dpSpacer(8))

        val ctrl2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        ctrl2.addView(small("اشتغل (طبّق الجهاز)", 0xFF30A46C.toInt(), Color.WHITE) { applyCurrent() }, weight())
        ctrl2.addView(space(dp(6)))
        ctrl2.addView(small("مسح كل الأكواد", 0xFF3A1E22.toInt(), 0xFFFF8A8A.toInt()) { clearAll() }, weight())
        body.addView(ctrl2)
        body.addView(dpSpacer(12))

        devices.forEachIndexed { i, d ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                setPadding(0, dp(3), 0, dp(3))
            }
            val name = TextView(this).apply {
                text = "${i + 1}. ${d.brand} — ${d.model}"
                setTextColor(textMain)
                textSize = 13.5f
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), 0, dp(8), 0)
            }
            row.addView(name, LinearLayout.LayoutParams(0, dp(44), 1f))
            row.addView(small("POWER", btnBg, textMain) {
                index = i
                sendPower(d)
                status.text = "بعت POWER لـ ${d.brand} ${d.model}"
            }, LinearLayout.LayoutParams(dp(78), dp(44)))
            row.addView(space(dp(6)))
            row.addView(small("اشتغل", 0xFF17322A.toInt(), 0xFF6EE7B7.toInt()) {
                index = i
                applyDevice(d)
            }, LinearLayout.LayoutParams(dp(66), dp(44)))
            body.addView(row)
        }

        outer.addView(body)
        setContentView(ScrollView(this).apply {
            setBackgroundColor(bgOuter)
            isFillViewport = true
            addView(outer)
        })
    }

    // ---------- data ----------

    private fun loadDevices() {
        try {
            val text = assets.open("irdb_nec.json").bufferedReader().use { it.readText() }
            val root = JSONObject(text)
            val arr = root.getJSONArray("devices")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val btns = mutableMapOf<String, Int>()
                val bo = o.getJSONObject("buttons")
                bo.keys().forEach { k -> btns[k] = bo.getInt(k) }
                devices.add(Dev(o.getString("brand"), o.getString("model"), o.getInt("addr"), o.getInt("sub"), btns))
            }
        } catch (e: Exception) {
            toast("مشكلة في قراءة الأكواد: ${e.message}")
        }
    }

    // ---------- actions ----------

    private fun startAll() {
        if (devices.isEmpty()) return
        stopAll()
        index = 0
        running = true
        handler.post(tick)
    }

    private fun stopAll() {
        running = false
        handler.removeCallbacksAndMessages(null)
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!running || index >= devices.size) {
                running = false
                if (index >= devices.size) status.text = "خلصت الليستة — مفيش جهاز استجاب؟ جرّب تاني أو استخدم البحث اليدوي."
                return
            }
            val d = devices[index]
            sendPower(d)
            status.text = "بيجرّب ${index + 1}/${devices.size} — ${d.brand} ${d.model}"
            index++
            handler.postDelayed(this, 1500)
        }
    }

    private fun prev() {
        stopAll()
        if (index > 0) index--
        val d = devices.getOrNull(index) ?: return
        status.text = "${index + 1}/${devices.size} — ${d.brand} ${d.model}"
        sendPower(d)
    }

    private fun applyCurrent() {
        val d = devices.getOrNull(index) ?: devices.getOrNull(index - 1) ?: return
        applyDevice(d)
    }

    private fun applyDevice(d: Dev) {
        val map = mapOf(
            "power" to "POWER", "mute" to "MUTE",
            "0" to "0", "1" to "1", "2" to "2", "3" to "3", "4" to "4",
            "5" to "5", "6" to "6", "7" to "7", "8" to "8", "9" to "9",
            "up" to "UP", "down" to "DOWN", "left" to "LEFT", "right" to "RIGHT", "ok" to "OK",
            "menu" to "MENU", "exit" to "EXIT", "info" to "INFO", "back" to "BACK",
            "vol+" to "VOL +", "vol-" to "VOL −", "ch+" to "CH +", "ch-" to "CH −",
            "red" to "RED", "green" to "GREEN", "yellow" to "YELLOW", "blue" to "BLUE"
        )
        val ed = prefs.edit()
        var applied = 0
        map.forEach { (k, label) ->
            val f = d.buttons[k] ?: return@forEach
            ed.putString(label, "%08X".format(code(d.addr, d.sub, f)))
            applied++
        }
        val pf = d.buttons["power"]
        if (pf != null) ed.putString("last", "%08X".format(code(d.addr, d.sub, pf)))
        ed.apply()
        status.text = "اتطبّق ${d.brand} ${d.model} — $applied زرار"
        toast("اتحفظ: ${d.brand} ${d.model}")
    }

    private fun clearAll() {
        stopAll()
        prefs.edit().clear().apply()
        status.text = "اتمسحت كل الأكواد"
        toast("اتمسحت كل الأكواد")
    }

    // ---------- ir ----------

    private fun code(d: Int, s: Int, f: Int): Long =
        (d.toLong() and 0xFF) or ((s.toLong() and 0xFF) shl 8) or
        ((f.toLong() and 0xFF) shl 16) or (((f.toLong() xor 0xFF) and 0xFF) shl 24)

    private fun sendPower(d: Dev) {
        val f = d.buttons["power"] ?: return
        send(code(d.addr, d.sub, f))
    }

    private fun send(c: Long) {
        if (!ir.hasIrEmitter()) {
            toast("مفيش IR في الموبايل")
            return
        }
        val p = mutableListOf(9000, 4500)
        for (i in 0 until 32) {
            p.add(560)
            p.add(if ((c shr i) and 1L == 1L) 1690 else 560)
        }
        p.add(560)
        try {
            ir.transmit(38000, p.toIntArray())
        } catch (e: Exception) {
            toast("الارسال فشل: ${e.message}")
        }
    }

    // ---------- ui ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun dpSpacer(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }

    private fun space(w: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(w), 1) }

    private fun weight() = LinearLayout.LayoutParams(0, dp(46), 1f)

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
            textSize = 12.5f
            background = bgDrawable(normal, if (normal == btnBg) btnPressed else normal, 13)
            stateListAnimator = null
            minHeight = 0
            minWidth = 0
            setPadding(dp(4), 0, dp(4), 0)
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
