package com.taha.aegis.automation

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.view.WindowManager

class AutoTapPickerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        window.setStatusBarColor(Color.TRANSPARENT)
        window.setNavigationBarColor(Color.TRANSPARENT)
        setContentView(PickerView())
    }

    private inner class PickerView : View(this@AutoTapPickerActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var tapX = -1f
        private var tapY = -1f

        init {
            setBackgroundColor(Color.argb(70, 0, 0, 0))
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = 18f
            paint.color = Color.WHITE
            canvas.drawText("Drag to the button, then release", 24f, 42f, paint)
            if (tapX >= 0f && tapY >= 0f) {
                paint.color = Color.rgb(83, 224, 177)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 4f
                canvas.drawCircle(tapX, tapY, 28f, paint)
                canvas.drawLine(tapX - 42f, tapY, tapX + 42f, tapY, paint)
                canvas.drawLine(tapX, tapY - 42f, tapX, tapY + 42f, paint)
                paint.style = Paint.Style.FILL
                paint.textSize = 15f
                canvas.drawText("${tapX.toInt()}, ${tapY.toInt()}", tapX + 34f, tapY - 30f, paint)
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
                tapX = event.rawX
                tapY = event.rawY
                invalidate()
                return true
            }
            if (event.action == MotionEvent.ACTION_UP) {
                setResult(RESULT_OK, intent.putExtra("x", tapX.toInt()).putExtra("y", tapY.toInt()))
                finish()
                return true
            }
            return true
        }
    }
}
