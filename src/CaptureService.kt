package com.tawla.helper

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class OverlayView(c: Context) : View(c) {
    var lines: Array<String> = arrayOf("", "", "", "")
    var arrows: ArrayList<FloatArray> = ArrayList()
    var panelX = 8f
    var panelTop = 20f
    var panelW = 400f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun wrap(s: String, maxChars: Int): List<String> {
        val out = ArrayList<String>()
        var cur = ""
        for (word in s.split(" ")) {
            if (word.isEmpty()) continue
            if (cur.isEmpty()) {
                cur = word
            } else if (cur.length + 1 + word.length <= maxChars) {
                cur = cur + " " + word
            } else {
                out.add(cur)
                cur = word
            }
        }
        if (cur.isNotEmpty()) out.add(cur)
        return out
    }

    override fun onDraw(cv: Canvas) {
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        cv.save()
        cv.translate(-loc[0].toFloat(), -loc[1].toFloat())
        p.textSize = 22f
        val maxChars = Math.max(10, (panelW / 11.5f).toInt())
        val colors = intArrayOf(Color.WHITE, Color.YELLOW, Color.LTGRAY, Color.CYAN)
        val rowsText = ArrayList<String>()
        val rowsColor = ArrayList<Int>()
        for (k in 0 until 4) {
            for (line in wrap(lines[k], maxChars)) {
                rowsText.add(line)
                rowsColor.add(colors[k])
            }
        }
        val lineH = 30f
        val panelH = rowsText.size * lineH + 16f
        p.style = Paint.Style.FILL
        p.color = Color.argb(205, 0, 0, 0)
        cv.drawRoundRect(RectF(panelX - 6f, panelTop - 8f, panelX + panelW + 6f, panelTop + panelH), 12f, 12f, p)
        var y = panelTop + 22f
        for (k in rowsText.indices) {
            p.color = rowsColor[k]
            cv.drawText(rowsText[k], panelX, y, p)
            y += lineH
        }
        for (a in arrows) {
            drawArrow(cv, a[0], a[1], a[2], a[3])
        }
        cv.restore()
    }

    private fun drawArrow(cv: Canvas, x1: Float, y1: Float, x2: Float, y2: Float) {
        p.style = Paint.Style.STROKE
        p.strokeWidth = 14f
        p.color = Color.rgb(255, 60, 60)
        cv.drawLine(x1, y1, x2, y2, p)
        val dx = x2 - x1
        val dy = y2 - y1
        val len = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
        if (len < 1f) return
        val ux = dx / len
        val uy = dy / len
        val nx = -uy
        val ny = ux
        val path = Path()
        path.moveTo(x2, y2)
        path.lineTo(x2 - ux * 38f + nx * 18f, y2 - uy * 38f + ny * 18f)
        path.lineTo(x2 - ux * 38f - nx * 18f, y2 - uy * 38f - ny * 18f)
        path.close()
        p.style = Paint.Style.FILL
        cv.drawPath(path, p)
    }
}

class CaptureService : Service() {
    private var proj: MediaProjection? = null
    private var reader: ImageReader? = null
    private var view: OverlayView? = null
    private var wm: WindowManager? = null
    private val ui = Handler(Looper.getMainLooper())
    private var worker: HandlerThread? = null
    private var bg: Handler? = null
    private var w = 0
    private var hh = 0
    private var buf: IntArray? = null
    private var bufSt = 0
    private var lastSig = ""
    private var stable = 0
    private var lastAnalyzedSig = ""
    private var lastChoices: List<Choice> = ArrayList()
    private var lastBox: Box? = null
    private var lastMe = 1
    private var btnBox: LinearLayout? = null
    @Volatile private var running = false
    @Volatile private var paused = false
    @Volatile private var meColor = 1
    @Volatile private var autoOn = false
    @Volatile private var analyzeNow = false
    @Volatile private var d1Override = 0
    @Volatile private var d2Override = 0

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        if (i == null) return START_NOT_STICKY
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("cap", "Capture", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "cap")
            .setContentTitle("Tawla Helper")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(1, n)
        }
        val code = i.getIntExtra("code", 0)
        @Suppress("DEPRECATION")
        val data = i.getParcelableExtra<Intent>("data") ?: return START_NOT_STICKY
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val mp = mpm.getMediaProjection(code, data)
        proj = mp
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopSelf()
            }
        }, ui)
        val dm = DisplayMetrics()
        val wmg = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        wm = wmg
        @Suppress("DEPRECATION")
        wmg.defaultDisplay.getRealMetrics(dm)
        w = dm.widthPixels
        hh = dm.heightPixels
        val r = ImageReader.newInstance(w, hh, PixelFormat.RGBA_8888, 2)
        reader = r
        mp.createVirtualDisplay("cap", w, hh, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null)
        val v = OverlayView(this)
        view = v
        val lp = WindowManager.LayoutParams(
            -1, -1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT)
        wmg.addView(v, lp)

        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        val bOn = TextView(this)
        val bMe = TextView(this)
        val bAuto = TextView(this)
        val bGo = TextView(this)
        val bD1 = TextView(this)
        val bD2 = TextView(this)
        for (tv in arrayOf(bOn, bMe, bAuto, bGo, bD1, bD2)) {
            tv.setTextColor(Color.YELLOW)
            tv.textSize = 15f
            tv.setBackgroundColor(Color.rgb(20, 20, 20))
            tv.setPadding(22, 16, 22, 16)
            tv.gravity = Gravity.CENTER
        }
        bOn.text = "ON"
        bMe.text = "me: WHITE"
        bAuto.text = "AUTO OFF"
        bGo.text = "ANALYZE"
        bD1.text = "D1 auto"
        bD2.text = "D2 auto"
        bOn.setOnClickListener {
            paused = !paused
            bOn.text = if (paused) "OFF" else "ON"
            view?.visibility = if (paused) View.INVISIBLE else View.VISIBLE
        }
        bMe.setOnClickListener {
            meColor = if (meColor == 1) 2 else 1
            bMe.text = if (meColor == 1) "me: WHITE" else "me: BLACK"
            lastSig = ""
            stable = 0
        }
        bAuto.setOnClickListener {
            autoOn = !autoOn
            bAuto.text = if (autoOn) "AUTO ON" else "AUTO OFF"
        }
        bGo.setOnClickListener {
            analyzeNow = true
        }
        bD1.setOnClickListener {
            d1Override = if (d1Override == 0 || d1Override >= 6) 1 else d1Override + 1
            bD1.text = "D1 " + d1Override
        }
        bD1.setOnLongClickListener {
            d1Override = 0
            bD1.text = "D1 auto"
            true
        }
        bD2.setOnClickListener {
            d2Override = if (d2Override == 0 || d2Override >= 6) 1 else d2Override + 1
            bD2.text = "D2 " + d2Override
        }
        bD2.setOnLongClickListener {
            d2Override = 0
            bD2.text = "D2 auto"
            true
        }
        box.addView(bOn)
        box.addView(bMe)
        box.addView(bAuto)
        box.addView(bGo)
        box.addView(bD1)
        box.addView(bD2)
        val lp2 = WindowManager.LayoutParams(
            -2, -2,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT)
        lp2.gravity = Gravity.BOTTOM or Gravity.START
        lp2.x = 8
        lp2.y = 16
        wmg.addView(box, lp2)
        btnBox = box

        val t = HandlerThread("analyzer")
        t.start()
        worker = t
        val b = Handler(t.looper)
        bg = b
        running = true
        b.post(tick)
        return START_NOT_STICKY
    }

    private fun effectiveDice(rd: Reading): IntArray? {
        val rdd = rd.dice
        val a = if (d1Override > 0) d1Override else (if (rdd != null) rdd[0] else 0)
        val b = if (d2Override > 0) d2Override else (if (rdd != null) rdd[1] else 0)
        if (a <= 0 || b <= 0) return null
        return intArrayOf(a, b)
    }

    private var panelX = 8f
    private var panelTop = 20f
    private var panelW = 400f

    private fun show(lines: Array<String>, arrows: ArrayList<FloatArray>) {
        val px = panelX
        val py = panelTop
        val pw = panelW
        ui.post {
            val v = view
            if (v != null) {
                v.lines = lines
                v.arrows = arrows
                v.panelX = px
                v.panelTop = py
                v.panelW = pw
                v.invalidate()
            }
        }
    }

    private fun work() {
        val img = reader?.acquireLatestImage()
        if (img != null) {
            val pl = img.planes[0]
            val st = pl.rowStride / pl.pixelStride
            val bmp = Bitmap.createBitmap(st, img.height, Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(pl.buffer)
            img.close()
            var b = buf
            if (b == null || b.size != st * hh) {
                b = IntArray(st * hh)
                buf = b
            }
            bufSt = st
            bmp.getPixels(b, 0, st, 0, 0, st, hh)
            bmp.recycle()
        }
        val px = buf ?: return
        panelX = 8f
        panelTop = 20f
        panelW = w * 0.45f
        if (w < hh) {
            show(arrayOf("Turn the phone sideways (landscape)", "", "", ""), ArrayList())
            return
        }
        val rd = Vision.read(px, bufSt, w, hh)
        if (rd == null) {
            show(arrayOf("No board found: open the game in landscape", "", "", ""), ArrayList())
            return
        }
        val bxp = rd.box
        panelTop = (bxp.y0 + 10).toFloat()
        val room = bxp.x0 - 16
        panelW = (if (room < 260) 260 else room).toFloat()
        val sig = rd.signature()
        if (sig == lastSig) {
            stable++
        } else {
            lastSig = sig
            stable = 1
        }
        val me = meColor
        val fr = Vision.toFrames(me, rd.col, rd.cnt)
        val mine = fr[0]
        val opp = fr[1]
        val dice = effectiveDice(rd)
        var nMine = 0
        var nOpp = 0
        for (k in 0 until 24) {
            if (rd.col[k] == me) {
                nMine += rd.cnt[k]
            } else if (rd.col[k] != 0) {
                nOpp += rd.cnt[k]
            }
        }
        val diceKey = if (dice == null) "-" else dice[0].toString() + "," + dice[1].toString()
        val fullSig = sig + "#" + me + "#" + diceKey
        val stableNow = stable >= 2
        val countsOk = nMine <= 15 && nOpp <= 15
        if (dice != null && stableNow && countsOk &&
            (analyzeNow || (autoOn && fullSig != lastAnalyzedSig))) {
            lastChoices = Bg.best(mine, opp, dice[0], dice[1], 3)
            lastAnalyzedSig = fullSig
            lastBox = rd.box
            lastMe = me
            analyzeNow = false
        }
        val shown = fullSig == lastAnalyzedSig && lastChoices.isNotEmpty()
        val arrows = ArrayList<FloatArray>()
        var l2 = if (stableNow) "press ANALYZE" else "reading the screen..."
        if (shown) {
            val top = lastChoices[0]
            l2 = "best: " + Bg.movesText(top.steps) + "   (score " + String.format("%.1f", top.score) + ")"
            val bx = lastBox
            if (bx != null) {
                for (stp in top.steps) {
                    val a = Vision.screenPoint(lastMe, stp[0], bx)
                    val c = Vision.screenPoint(lastMe, stp[1], bx)
                    arrows.add(floatArrayOf(a[0], a[1], c[0], c[1]))
                }
            }
        }
        val myPips = Bg.pips(mine)
        val oppPips = Bg.pips(Bg.frame(opp))
        val who = if (me == 1) "WHITE (bottom)" else "BLACK (top)"
        val l1 = "me: " + who + "   pips " + myPips + " : " + oppPips + "   checkers " + nMine + " / " + nOpp
        val diceTxt = if (dice == null) "dice: not clear, use D1 / D2" else "dice: " + dice[0] + " - " + dice[1]
        val l3 = diceTxt + "   |   AUTO " + (if (autoOn) "on" else "off")
        val l4 = if (!countsOk) "checker count is wrong: check the screen" else "if a checker or die is wrong, fix it with the buttons"
        show(arrayOf(l1, l2, l3, l4), arrows)
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            try {
                if (!paused) work()
            } catch (e: Throwable) {
                show(arrayOf("error", e.toString(), "", ""), ArrayList())
            }
            bg?.postDelayed(this, 700)
        }
    }

    override fun onDestroy() {
        running = false
        bg?.removeCallbacksAndMessages(null)
        worker?.quitSafely()
        try {
            view?.let { wm?.removeView(it) }
            btnBox?.let { wm?.removeView(it) }
        } catch (e: Exception) {
        }
        reader?.close()
        proj?.stop()
        super.onDestroy()
    }
}
