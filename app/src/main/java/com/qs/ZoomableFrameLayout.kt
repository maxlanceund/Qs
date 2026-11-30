package com.qs

import android.content.Context
import android.graphics.Matrix
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.widget.FrameLayout
import kotlin.math.max
import kotlin.math.min

class ZoomableFrameLayout @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val matrix = Matrix()
    private var scale = 1f
    private var transX = 0f
    private var transY = 0f

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            scale *= detector.scaleFactor
            scale = clamp(scale, 1f, 3f)
            applyMatrix()
            return true
        }
    })

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (scale > 1.01f) {
                scale = 1f
                transX = 0f
                transY = 0f
            } else {
                scale = 2f
                transX = width / 2f - e.x * 2f
                transY = height / 2f - e.y * 2f
            }
            applyMatrix()
            return true
        }
    })

    init {
        clipChildren = false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        scaleDetector.onTouchEvent(event)
        if (scale > 1.01f) {
            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    transX += dx
                    transY += dy
                    applyMatrix()
                }
            }
        }
        lastX = event.x
        lastY = event.y
        return true
    }

    private var lastX = 0f
    private var lastY = 0f

    private fun applyMatrix() {
        matrix.reset()
        matrix.postScale(scale, scale, width / 2f, height / 2f)
        matrix.postTranslate(transX, transY)
        for (i in 0 until childCount) {
            getChildAt(i).transformationMatrix = matrix
        }
    }

    private fun clamp(v: Float, minV: Float, maxV: Float) = min(maxV, max(minV, v))

    // 缩放状态，给外层ViewPager2判断是否拦截翻页
    fun isZoomed(): Boolean = scale > 1.01f
}
