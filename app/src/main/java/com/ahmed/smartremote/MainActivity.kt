package com.ahmed.smartremote

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.hardware.ConsumerIrManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var ir: ConsumerIrManager
    private val prefs by lazy { getSharedPreferences("codes", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())

    private val rows = listOf(
        listOf("POWER", "MUTE"),
        listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"),
        listOf("RECALL", "0", "ZOOM"),
        listOf("EPG", "INFO", "FAV", "SAT"),
        listOf("FIND", "SUB"), listOf("PAGE-", "TXT", "AUDIO", "PAGE+"),
        listOf("RED", "GREEN", "YELLOW", "BLUE"),
        listOf("UP"), listOf("LEFT", "OK", "RIGHT"), listOf("DOWN"),
        listOf("MENU", "EXIT"),
        listOf("REW", "PLAY", "FWD", "STOP"),
        listOf("PREV", "PAUSE", "NEXT", "REC"),
        listOf("TV/RD")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ir = getSystemService(CONSUMER_IR_SERVICE) as ConsumerIrManager
        if (!ir.hasIrEmitter()) toast("الموبايل ده مفيهوش IR")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(24, 48, 24, 48)
        }

        val hint = TextView(this).apply {
            text = "دوس على أي زرار يشغّل. ضغطة طويلة تفتح البحث عن كود الزرار."
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 16)
        }
        root.addView(hint)

        rows.forEach { names ->
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER }
            names.forEach { name ->
                row.addView(button(name) { press(name) }.apply {
                    when (name) {
                        "RED" -> setBackgroundColor(Color.rgb(211, 47, 47))
                        "GREEN" -> setBackgroundColor(Color.rgb(0, 150, 136))
                        "YELLOW" -> setBackgroundColor(Color.rgb(251, 192, 45))
                        "BLUE" -> setBackgroundColor(Color.rgb(25, 118, 210))
                    }
                    setOnLongClickListener { learn(name); true }
                }, LinearLayout.LayoutParams(0, 140, 1f).apply { setMargins(6, 6, 6, 6) })
            }
            root.addView(row)
        }
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun button(t: String, click: () -> Unit) = Button(this).apply {
        text = t
        isAllCaps = false
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            click()
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun press(name: String) {
        val code = prefs.getString(name, null)?.toLongOrNull(16)
        if (code == null) learn(name) else send(code)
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

    private fun nec(a: Int, c: Int): Long =
        a.toLong() or ((a xor 0xFF).toLong() shl 8) or
        (c.toLong() shl 16) or ((c xor 0xFF).toLong() shl 24)

    private fun learn(name: String) {
        // البحث بيبدأ دايماً من address 0x00 و command 0x00،
        // ويمشي على الـ commands 0x00..0xFF قبل ما يزوّد الـ address.
        var a = 0
        var c = 0
        var running = false

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(32, 16, 32, 16)
        }
        val info = TextView(this).apply {
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 8)
        }
        val manual = EditText(this).apply {
            hint = "أو اكتب الكود HEX"
            setText(prefs.getString(name, ""))
        }

        fun show() {
            info.text = "Address %02X   Command %02X\n%s".format(a, c, "%08X".format(nec(a, c)))
        }

        fun sendHere() {
            send(nec(a, c))
        }

        fun step(d: Int) {
            val n = (a * 256 + c + d + 65536) % 65536
            a = n / 256
            c = n % 256
            show()
            sendHere()
        }

        var burstLeft = 0

        fun stop() {
            running = false
            burstLeft = 0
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

        fun line(vararg b: Button) = LinearLayout(this).apply {
            b.forEach { addView(it, LinearLayout.LayoutParams(0, -2, 1f)) }
        }

        box.addView(info)
        box.addView(line(
            button("◀ السابق") { stop(); step(-1) },
            button("ابعت") { stop(); manual.text.toString().toLongOrNull(16)?.let { send(it) } },
            button("التالي ▶") { stop(); step(1) }
        ))
        box.addView(line(
            button("تلقائي") {
                stop()
                a = 0
                c = 0
                show()
                running = true
                handler.post(tick)
            },
            button("وقّف") { stop() },
            button("جرّب 20 كود") {
                stop()
                burstLeft = 20
                running = true
                handler.post(burstTick)
            }
        ))
        box.addView(line(
            button("Address +1") { stop(); a = (a + 1) % 256; c = 0; show(); sendHere() },
            button("من الأول 00") { stop(); a = 0; c = 0; show() },
            button("مسح الكود") {
                prefs.edit().remove(name).apply()
                manual.setText("")
                toast("اتمسح كود $name")
            }
        ))
        box.addView(manual)
        if (prefs.getString(name, null) == null) show() else info.text = "الكود المحفوظ"

        AlertDialog.Builder(this)
            .setTitle(name)
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("حفظ") { _, _ ->
                val hex = manual.text.toString().trim()
                if (hex.toLongOrNull(16) != null) {
                    prefs.edit().putString(name, hex).putInt("addr", a).apply()
                    toast("اتحفظ كود $name")
                } else {
                    toast("الكود مش صح")
                }
            }
            .setNegativeButton("إلغاء", null)
            .setOnDismissListener { stop() }
            .show()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
