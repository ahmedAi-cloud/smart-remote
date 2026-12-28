package com.ahmed.smartremote

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.hardware.ConsumerIrManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ir = getSystemService(CONSUMER_IR_SERVICE) as ConsumerIrManager
        if (!ir.hasIrEmitter()) toast("الموبايل ده مفيهوش IR")

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgOuter)
            setPadding(dp(14), dp(20), dp(14), dp(28))
        }

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(bodyTop, bodyBottom)).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), strokeCol)
            }
            elevation = dp(10).toFloat()
            setPadding(dp(16), dp(18), dp(16), dp(24))
        }

        // ---- header ----
        body.addView(TextView(this).apply {
            text = "ريموت أحمد"
            setTextColor(textMuted)
            textSize = 15f
            gravity = Gravity.CENTER
            letterSpacing = 0.08f
        })
        body.addView(TextView(this).apply {
            text = "دوس مطوّل على أي زرار عشان تعلّمه"
            setTextColor(0xFF6B7280.toInt())
            textSize = 11.5f
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(16))
        })

        // ---- ready codes ----
        body.addView(pillButton("أكواد جاهزة", 13.5f).apply {
            setOnClickListener {
                startActivity(android.content.Intent(this@MainActivity, ReadyCodesActivity::class.java))
            }
            setOnLongClickListener { false }
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)).apply {
            setMargins(0, 0, 0, dp(14))
        })

        // ---- power / mute ----
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        topRow.addView(squareButton("POWER", dp(74), 0xFFE5484D.toInt(), Color.WHITE, 0xFFB3383C.toInt()), weightParams())
        topRow.addView(space(dp(10)))
        topRow.addView(squareButton("MUTE", dp(74), 0xFFF5A524.toInt(), 0xFF1A1D24.toInt(), 0xFFD18A18.toInt()), weightParams())
        body.addView(topRow)

        // ---- d-pad ----
        body.addView(dpSpacer(16))
        body.addView(buildDpad(), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.CENTER_HORIZONTAL })

        // ---- menu row ----
        body.addView(dpSpacer(16))
        val menuRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        listOf("MENU", "EXIT", "INFO", "BACK").forEachIndexed { i, n ->
            if (i > 0) menuRow.addView(space(dp(8)))
            menuRow.addView(pillButton(n), weightParams(height = dp(44)))
        }
        body.addView(menuRow)

        // ---- numbers ----
        body.addView(dpSpacer(18))
        val nums = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
        nums.forEach { rowNames ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                gravity = Gravity.CENTER_HORIZONTAL
            }
            rowNames.forEach { n -> row.addView(circleButton(n, dp(64))) }
            body.addView(row)
            body.addView(dpSpacer(10))
        }
        val zeroRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        zeroRow.addView(space(dp(74)))
        zeroRow.addView(circleButton("0", dp(64)), LinearLayout.LayoutParams(dp(64), dp(64)).apply { setMargins(dp(5), 0, dp(5), 0) })
        zeroRow.addView(space(dp(74)))
        body.addView(zeroRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.CENTER_HORIZONTAL })

        // ---- colors ----
        body.addView(dpSpacer(18))
        val colorRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val colorDefs = listOf(
            Triple("RED", 0xFFE5484D.toInt(), Color.WHITE),
            Triple("GREEN", 0xFF30A46C.toInt(), Color.WHITE),
            Triple("YELLOW", 0xFFFACC15.toInt(), 0xFF1A1D24.toInt()),
            Triple("BLUE", 0xFF2563EB.toInt(), Color.WHITE)
        )
        colorDefs.forEachIndexed { i, c ->
            if (i > 0) colorRow.addView(space(dp(10)))
            colorRow.addView(colorSquare(c.first, c.second, c.third), weightParams(height = dp(46)))
        }
        body.addView(colorRow)

        // ---- volume / channel rockers ----
        body.addView(dpSpacer(18))
        val rockers = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        rockers.addView(rocker("VOL", "VOL +", "VOL −"), weightParams())
        rockers.addView(space(dp(12)))
        rockers.addView(rocker("CH", "CH +", "CH −"), weightParams())
        body.addView(rockers)

        // ---- extras ----
        body.addView(dpSpacer(20))
        body.addView(TextView(this).apply {
            text = "أزرار إضافية"
            setTextColor(0xFF6B7280.toInt())
            textSize = 11.5f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(10))
        })
        val extras = listOf(
            listOf("RECALL", "ZOOM", "EPG"),
            listOf("FAV", "SAT", "FIND"),
            listOf("SUB", "TXT", "AUDIO"),
            listOf("PAGE−", "PAGE+", "TV/RD"),
            listOf("REW", "PLAY", "FWD"),
            listOf("STOP", "PAUSE", "REC"),
            listOf("PREV", "NEXT")
        )
        extras.forEach { names ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_LTR
            }
            names.forEachIndexed { i, n ->
                if (i > 0) row.addView(space(dp(8)))
                row.addView(pillButton(n, 12.5f), weightParams(height = dp(42)))
            }
            body.addView(row)
            body.addView(dpSpacer(8))
        }

        outer.addView(body)
        setContentView(ScrollView(this).apply {
            setBackgroundColor(bgOuter)
            isFillViewport = true
            addView(outer)
        })
    }

    // ---------- ui helpers ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun dpSpacer(h: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(h))
    }

    private fun space(w: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(dp(w), 1)
    }

    private fun weightParams(height: Int = LinearLayout.LayoutParams.WRAP_CONTENT) =
        LinearLayout.LayoutParams(0, height, 1f)

    private fun bg(normal: Int, pressed: Int, radiusDp: Int, stroke: Int? = strokeCol): StateListDrawable {
        val n = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(normal)
            if (stroke != null) setStroke(dp(1), stroke)
        }
        val p = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(pressed)
            if (stroke != null) setStroke(dp(1), stroke)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), p)
            addState(intArrayOf(), n)
        }
    }

    private fun pressScale(v: View) {
        v.setOnTouchListener { view, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(70).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    view.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
            }
            false
        }
    }

    private fun styledButton(label: String, textColor: Int, textSize: Float, bgDrawable: android.graphics.drawable.Drawable): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(textColor)
            this.textSize = textSize
            background = bgDrawable
            stateListAnimator = null
            minHeight = 0
            minWidth = 0
            setPadding(dp(4), 0, dp(4), 0)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                press(label)
            }
            setOnLongClickListener { learn(label); true }
            pressScale(this)
        }

    private fun pillButton(label: String, size: Float = 13f) =
        styledButton(label, textMain, size, bg(btnBg, btnPressed, 14))

    private fun circleButton(label: String, sizePx: Int): Button {
        val b = styledButton(label, textMain, 17f, bg(btnBg, btnPressed, 100))
        b.layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply { setMargins(dp(5), 0, dp(5), 0) }
        return b
    }

    private fun squareButton(label: String, sizePx: Int, normal: Int, fg: Int, pressed: Int): Button {
        val b = styledButton(label, fg, 13f, bg(normal, pressed, 18))
        b.layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply { setMargins(dp(5), 0, dp(5), 0) }
        return b
    }

    private fun colorSquare(label: String, normal: Int, fg: Int): Button =
        styledButton(label, fg, 11f, bg(normal, darken(normal), 12))

    private fun darken(c: Int): Int {
        val r = (Color.red(c) * 0.82).toInt()
        val g = (Color.green(c) * 0.82).toInt()
        val b = (Color.blue(c) * 0.82).toInt()
        return Color.rgb(r, g, b)
    }

    private fun rocker(label: String, plus: String, minus: String): LinearLayout {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        wrap.addView(TextView(this).apply {
            text = label
            setTextColor(0xFF6B7280.toInt())
            textSize = 10.5f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(6))
        })
        val holder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg(btnBg, btnBg, 16)
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        val top = styledButton(plus, textMain, 15f, bg(btnBg, btnPressed, 14))
        top.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44))
        val bottom = styledButton(minus, textMain, 15f, bg(btnBg, btnPressed, 14))
        bottom.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44))
        holder.addView(top)
        holder.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
            setBackgroundColor(strokeCol)
        })
        holder.addView(bottom)
        wrap.addView(holder)
        return wrap
    }

    private fun buildDpad(): FrameLayout {
        val size = dp(228)
        val pad = FrameLayout(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            layoutParams = FrameLayout.LayoutParams(size, size)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF181B21.toInt())
                setStroke(dp(1), strokeCol)
            }
            elevation = dp(4).toFloat()
        }
        val arrowSize = dp(58)
        fun arrow(name: String, symbol: String, gravity: Int, topM: Int = 0, bottomM: Int = 0, leftM: Int = 0, rightM: Int = 0): Button {
            val b = styledButton(name, textMain, 16f, bg(btnBg, btnPressed, 100))
            b.text = symbol
            val lp = FrameLayout.LayoutParams(arrowSize, arrowSize)
            lp.gravity = gravity
            lp.topMargin = dp(topM)
            lp.bottomMargin = dp(bottomM)
            lp.leftMargin = dp(leftM)
            lp.rightMargin = dp(rightM)
            b.layoutParams = lp
            return b
        }
        pad.addView(arrow("UP", "▲", Gravity.TOP or Gravity.CENTER_HORIZONTAL, topM = 12))
        pad.addView(arrow("DOWN", "▼", Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, bottomM = 12))
        pad.addView(arrow("LEFT", "◀", Gravity.LEFT or Gravity.CENTER_VERTICAL, leftM = 12))
        pad.addView(arrow("RIGHT", "▶", Gravity.RIGHT or Gravity.CENTER_VERTICAL, rightM = 12))

        val ok = styledButton("OK", Color.WHITE, 16f, bg(accent, 0xFF1D4ED8.toInt(), 100, null))
        val okSize = dp(86)
        ok.layoutParams = FrameLayout.LayoutParams(okSize, okSize).apply { gravity = Gravity.CENTER }
        pad.addView(ok)
        return pad
    }

    // ---------- ir ----------

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun press(name: String) {
        val stored = prefs.getString(name, null)
        if (stored != null && stored.isNotBlank()) {
            prefs.edit().putString("last", stored).apply()
            sendValue(stored)
            return
        }
        val last = prefs.getString("last", null)
        if (last != null && last.isNotBlank()) {
            toast("مفيش كود محفوظ — بعت آخر كود")
            sendValue(last)
        } else {
            toast("مفيش كود محفوظ — دوس مطوّل على الزرار عشان تعلّمه")
        }
    }

    // القيمة إما HEX لكود NEC، أو "تردد:نبضات,نبضات,..." لأي بروتوكول جاهز
    private fun sendValue(value: String) {
        val v = value.trim()
        if (v.contains(':')) {
            val parts = v.split(':', limit = 2)
            val freq = parts[0].trim().toIntOrNull() ?: 38000
            val pat = parts[1].split(',').mapNotNull { it.trim().toIntOrNull() }.toIntArray()
            if (pat.size >= 4) {
                if (!ir.hasIrEmitter()) { toast("مفيش IR في الموبايل"); return }
                try { ir.transmit(freq, pat) } catch (e: Exception) { toast("الارسال فشل: ${e.message}") }
                return
            }
        }
        v.toLongOrNull(16)?.let { send(it) }
    }

    // NEC: 38kHz, LSB first
    private fun send(code: Long) {
        if (!ir.hasIrEmitter()) {
            toast("مفيش IR في الموبايل")
            return
        }
        val p = mutableListOf(9000, 4500)
        for (i in 0 until 32) {
            p.add(560)
            p.add(if ((code shr i) and 1L == 1L) 1690 else 560)
        }
        p.add(560)
        try {
            ir.transmit(38000, p.toIntArray())
        } catch (e: Exception) {
            toast("الارسال فشل: ${e.message}")
        }
    }

    private fun necExt(a: Int, s: Int, c: Int): Long =
        (a.toLong() and 0xFF) or ((s.toLong() and 0xFF) shl 8) or
        ((c.toLong() and 0xFF) shl 16) or (((c.toLong() xor 0xFF) and 0xFF) shl 24)

    private fun nec(a: Int, c: Int): Long =
        a.toLong() or ((a xor 0xFF).toLong() shl 8) or
        (c.toLong() shl 16) or ((c xor 0xFF).toLong() shl 24)

    private fun learn(name: String) {
        var a = prefs.getInt("addr", 0)
        var s = prefs.getInt("sub", a xor 0xFF)
        var c = 0
        var running = false

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(20), dp(18), dp(20), dp(8))
        }
        val title = TextView(this).apply {
            text = name
            setTextColor(textMain)
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(10))
        }
        val info = TextView(this).apply {
            setTextColor(0xFF93C5FD.toInt())
            textSize = 22f
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(12))
        }
        val manual = EditText(this).apply {
            hint = "أو اكتب الكود HEX"
            setTextColor(textMain)
            setHintTextColor(0xFF6B7280.toInt())
            setText(prefs.getString(name, ""))
            background = bg(0xFF14161B.toInt(), 0xFF14161B.toInt(), 12)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        fun show() {
            info.text = "%08X".format(necExt(a, s, c)) + "\n" + "Address %02X / %02X   Command %02X".format(a, s, c)
        }

        fun sendHere() {
            send(necExt(a, s, c))
        }

        fun step(d: Int) {
            val n = (a * 256 + c + d + 65536) % 65536
            a = n / 256
            c = n % 256
            show()
            sendHere()
        }

        var burstLeft = 0
        var scanning = false

        fun stop() {
            running = false
            burstLeft = 0
            scanning = false
            handler.removeCallbacksAndMessages(null)
        }

        val tick = object : Runnable {
            override fun run() {
                if (!running) return
                step(1)
                handler.postDelayed(this, 400)
            }
        }
        val burstTick = object : Runnable {
            override fun run() {
                if (!running || burstLeft <= 0) {
                    stop()
                    return
                }
                burstLeft--
                step(1)
                handler.postDelayed(this, 120)
            }
        }

        val scanTick = object : Runnable {
            override fun run() {
                if (!scanning) return
                if (c >= 255) {
                    scanning = false
                    toast("خلصت الأوامر الـ256 على العنوان ${"%02X".format(a)}")
                    return
                }
                c++
                show()
                sendHere()
                handler.postDelayed(this, 600)
            }
        }

        fun line(vararg b: Button) = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            b.forEachIndexed { i, btn ->
                if (i > 0) addView(space(dp(6)))
                addView(btn, LinearLayout.LayoutParams(0, dp(46), 1f))
            }
        }

        fun small(label: String) = styledButton(label, textMain, 12.5f, bg(btnBg, btnPressed, 12))

        box.addView(title)
        box.addView(info)
        box.addView(line(
            small("◀ السابق").apply { setOnClickListener { stop(); step(-1) } },
            small("ابعت").apply { setOnClickListener { stop(); manual.text.toString().toLongOrNull(16)?.let { send(it) } } },
            small("التالي ▶").apply { setOnClickListener { stop(); step(1) } }
        ))
        box.addView(dpSpacer(6))
        box.addView(line(
            small("تلقائي").apply {
                setOnClickListener {
                    stop(); a = 0; c = 0; show(); running = true; handler.post(tick)
                }
            },
            small("وقّف").apply { setOnClickListener { stop() } },
            small("جرّب 20 كود").apply {
                setOnClickListener {
                    stop(); burstLeft = 20; running = true; handler.post(burstTick)
                }
            }
        ))
        box.addView(dpSpacer(6))
        box.addView(line(
            small("Address +1").apply { setOnClickListener { stop(); a = (a + 1) % 256; s = a xor 0xFF; c = 0; show(); sendHere() } },
            small("من الأول 00").apply { setOnClickListener { stop(); a = 0; c = 0; show() } },
            small("مسح الكود").apply {
                setOnClickListener {
                    prefs.edit().remove(name).apply()
                    manual.setText("")
                    toast("اتمسح كود $name")
                }
            }
        ))
        box.addView(dpSpacer(6))
        box.addView(styledButton("افحص كل الأوامر على نفس العنوان", textMain, 12.5f, bg(0xFF4C3A8A.toInt(), 0xFF3B2C6E.toInt(), 12)).apply {
            setOnClickListener {
                stop()
                c = 0
                show()
                scanning = true
                handler.post(scanTick)
            }
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)))
        box.addView(dpSpacer(8))
        box.addView(manual)
        if (prefs.getString(name, null) == null) show() else info.text = "الكود المحفوظ"

        val dlg = AlertDialog.Builder(this)
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("حفظ") { _, _ ->
                val hex = manual.text.toString().trim()
                val value = hex.toLongOrNull(16)
                if (value != null) {
                    prefs.edit().putString(name, hex).putInt("addr", a).putInt("sub", s).putString("last", "%08X".format(value)).apply()
                    toast("اتحفظ كود $name")
                } else {
                    toast("الكود مش صح")
                }
            }
            .setNegativeButton("إلغاء", null)
            .create()
        dlg.setOnShowListener {
            dlg.window?.setBackgroundDrawable(GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(0xFF1A1D24.toInt())
                setStroke(dp(1), strokeCol)
            })
            dlg.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(0xFF60A5FA.toInt())
            dlg.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(textMuted)
        }
        dlg.setOnDismissListener { stop() }
        dlg.show()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
