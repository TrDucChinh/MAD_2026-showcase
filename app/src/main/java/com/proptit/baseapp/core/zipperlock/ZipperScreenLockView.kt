package com.proptit.baseapp.core.zipperlock

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.proptit.baseapp.R
import com.proptit.baseapp.ultis.orZero

//<uses-permission android:name="android.permission.SYSTEM_OVERLAY_WINDOW" />
//<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
//<uses-permission android:name="android.permission.DISABLE_KEYGUARD" />
class ZipperScreenLockView : View {
    private var mPaint: Paint? = null
    private var mPaintMask: Paint? = null
    private lateinit var mBitmapZipper: Bitmap
    private lateinit var mBitmapZipperLeft: Bitmap
    private lateinit var mBitmapZipperRight: Bitmap
    private lateinit var mBitmapZipperBg: Bitmap
    private lateinit var mBitmapZipperMask: Bitmap
    private lateinit var mBitmapBg: Bitmap

    private var wSize = 0.0
    private var hSize = 0.0
    private var xTouch = 0.0
    private var yTouch = 0.0
    private var isTouch = false
    private var isFirst = true
    private var moveY = 0.0
    private var wZipper = 0.0
    private val isShowBg = true

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        init()
        initView(context)
    }

    constructor(context: Context) : super(context) {
        init()
        initView(context)
    }

    private fun init() {
        mPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        mPaint?.isFilterBitmap = true
        mPaint?.isDither = true
        mPaintMask = Paint(Paint.ANTI_ALIAS_FLAG)
        mPaintMask?.isAntiAlias = true
        mPaintMask?.setXfermode(PorterDuffXfermode(PorterDuff.Mode.DST_IN))
    }

    private fun initView(context: Context) {
        mBitmapZipper =
            (ContextCompat.getDrawable(context, R.mipmap.zipper) as BitmapDrawable).bitmap
        mBitmapZipperLeft =
            (ContextCompat.getDrawable(context, R.mipmap.zipper_left) as BitmapDrawable).bitmap
        mBitmapZipperRight =
            (ContextCompat.getDrawable(context, R.mipmap.zipper_right) as BitmapDrawable).bitmap
        mBitmapZipperBg =
            (ContextCompat.getDrawable(context, R.mipmap.zipper_bg) as BitmapDrawable).bitmap
        mBitmapZipperMask =
            (ContextCompat.getDrawable(context, R.mipmap.zipper_bg_mask) as BitmapDrawable).bitmap
//        mBitmapBg = (ContextCompat.getDrawable(context, R.mipmap.bg) as BitmapDrawable).bitmap
    }

    private fun setBitmapSize(bitmap: Bitmap, w: Double, h: Double): Bitmap {
        val width = bitmap.width.orZero()
        val height = bitmap.height.orZero()
        val scaleWidth = (w / (width.toDouble())).toFloat()
        val scaleHeight = (h / (height.toDouble())).toFloat()
        val matrix = Matrix()
        matrix.postScale(scaleWidth, scaleHeight)
        return Bitmap.createBitmap(bitmap, 0, 0, width, height, matrix, true)
    }

    @Suppress("DEPRECATION")
    @SuppressLint("DrawAllocation")
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (isFirst) {
            wSize = width.toDouble()
            hSize = height.toDouble()
            //The zipper background image adapts to the wide and high proportions of this view
            mBitmapZipperBg =
                setBitmapSize(mBitmapZipperBg, wSize, wSize * ZIPPER_BG_HEIGHT / ZIPPER_BG_WIDTH)
            //The overlay image adapts to the wide and high scale changes of this view
            mBitmapZipperMask = setBitmapSize(
                mBitmapZipperMask,
                wSize,
                wSize * ZIPPER_MASK_HEIGHT / ZIPPER_MASK_WIDTH
            )
            //The background image adapts to the wide and high proportions of this view
//            mBitmapBg = setBitmapSize(mBitmapBg, wSize, wSize * BG_HEIGHT / BG_WIDTH)
            mBitmapZipper = setBitmapSize(mBitmapZipper, wSize * 0.12, wSize * 0.35)
            //According to the width of the zipper part (excluding the metal zipper part, only the cloth part) in the zipper background image, obtain the width of the zipper in this view after adaptation
            wZipper = wSize * ZIPPER_WIDTH / ZIPPER_BG_WIDTH
            //Based on the width of the zipper, calculate the equal width and height of the left and right zipper pictures, and make adaptations (here the left zipper diagram shall prevail, the right zipper is consistent with the left zipper, and the effect is the same as that of the left and right)
            mBitmapZipperLeft = setBitmapSize(
                mBitmapZipperLeft,
                wZipper * ZIPPER_LEFT_WIDTH / LEFT_ZIPPER_WIDTH,
                wZipper * ZIPPER_LEFT_HEIGHT / LEFT_ZIPPER_WIDTH
            )
            mBitmapZipperRight = setBitmapSize(
                mBitmapZipperRight,
                wZipper * ZIPPER_LEFT_WIDTH / LEFT_ZIPPER_WIDTH,
                wZipper * ZIPPER_LEFT_HEIGHT / LEFT_ZIPPER_WIDTH
            )
            isFirst = false
        }
        if (isTouch) {
            if ((yTouch - moveY) > 0) {
                //backgroundImageIsDrawnInAMovingState
//                if (isShowBg) {
//                    val mSrcRectBg = Rect(0, 0, mBitmapBg.width, mBitmapBg.height)
//                    val mDestRectBg = Rect(
//                        0,
//                        0,
//                        wSize.toInt(),
//                        hSize.toInt()
//                    )
//                    canvas.drawBitmap(mBitmapBg, mSrcRectBg, mDestRectBg, mPaint)
//                }
                //createANewLayer
                var i = 0
                if (isShowBg) {
                    i = canvas.saveLayer(
                        0f,
                        0f,
                        wSize.toFloat(),
                        hSize.toFloat(),
                        mPaint,
                        Canvas.ALL_SAVE_FLAG
                    )
                }
                //zipperBackgroundPictureMovingStateDrawing
                val mSrcRectZipperBg = Rect(0, 0, mBitmapZipperBg.width, mBitmapZipperBg.height)
                val mDestRectZipperBg = Rect(
                    0,
                    0,
                    wSize.toInt(),
                    hSize.toInt()
                )
                Log.i("Zipperbg Src:", mSrcRectZipperBg.toString())
                Log.i("Zipperbg Dest:", mDestRectZipperBg.toString())
                canvas.drawBitmap(mBitmapZipperBg, mSrcRectZipperBg, mDestRectZipperBg, mPaint)

                //overrideTheDrawingOfThePictureMovementState
                val mSrcRectZipperMask =
                    Rect(0, 0, mBitmapZipperMask.width, mBitmapZipperMask.height)
                val mDestRectZipperMask = Rect(
                    0,
                    INIT_HEIGHT_INT - mBitmapZipperMask.height + (yTouch - moveY).toInt(),
                    mBitmapZipperMask.width,
                    INIT_HEIGHT_INT + (yTouch - moveY).toInt()
                )
                canvas.drawBitmap(
                    mBitmapZipperMask,
                    mSrcRectZipperMask,
                    mDestRectZipperMask,
                    mPaintMask
                )
                //drawingOfTheLeftZipperPictureMovingState
                val mSrcRectZipperLeft = Rect(
                    0,
                    0,
                    mBitmapZipperLeft.width,
                    (INIT_HEIGHT_INT + yTouch - moveY).toInt()
                )
                val mDestRectZipperLeft = Rect(
                    (wSize / 2 - (INIT_HEIGHT_DOUBLE * mBitmapZipperLeft.width / mBitmapZipperLeft.height + ZIPPER_SCALE * wZipper) - (yTouch - moveY) * ZIPPER_LEFT_WIDTH_NO_ZIPPER / ZIPPER_LEFT_HEIGHT).toInt(),
                    0,
                    (wSize / 2 - (INIT_HEIGHT_DOUBLE * mBitmapZipperLeft.width / mBitmapZipperLeft.height + ZIPPER_SCALE * wZipper) + mBitmapZipperLeft.width - (yTouch - moveY) * ZIPPER_LEFT_WIDTH_NO_ZIPPER / ZIPPER_LEFT_HEIGHT).toInt(),
                    (INIT_HEIGHT_INT + yTouch - moveY).toInt()
                )
                canvas.drawBitmap(
                    mBitmapZipperLeft,
                    mSrcRectZipperLeft,
                    mDestRectZipperLeft,
                    mPaint
                )

                //drawingOfTheRightZipperPictureMovingState
                val mSrcRectZipperRight = Rect(
                    0,
                    0,
                    mBitmapZipperRight.width,
                    (INIT_HEIGHT_INT + yTouch - moveY).toInt()
                )
                val mDestRectZipperRight = Rect(
                    (wSize / 2 + (INIT_HEIGHT_DOUBLE * mBitmapZipperRight.width / mBitmapZipperRight.height + ZIPPER_SCALE * wZipper) - mBitmapZipperRight.width + (yTouch - moveY) * ZIPPER_LEFT_WIDTH_NO_ZIPPER / ZIPPER_LEFT_HEIGHT).toInt(),
                    0,
                    (wSize / 2 + (INIT_HEIGHT_DOUBLE * mBitmapZipperRight.width / mBitmapZipperRight.height + ZIPPER_SCALE * wZipper) + (yTouch - moveY) * ZIPPER_LEFT_WIDTH_NO_ZIPPER / ZIPPER_LEFT_HEIGHT).toInt(),
                    (INIT_HEIGHT_INT + yTouch - moveY).toInt()
                )
                canvas.drawBitmap(
                    mBitmapZipperRight,
                    mSrcRectZipperRight,
                    mDestRectZipperRight,
                    mPaint
                )

                //drawingOfTheMovingStateOfTheZipperPicture
                canvas.drawBitmap(
                    mBitmapZipper,
                    (wSize / 2 - mBitmapZipper.width / 2).toFloat(),
                    (yTouch - moveY).toFloat(),
                    mPaint
                )
                //endTheDrawingOfThisLayer
                if (isShowBg) {
                    canvas.restoreToCount(i)
                }
            } else {
                initState(canvas)
            }
        } else {
            initState(canvas)
        }
    }

    private fun initState(canvas: Canvas) {
        //Drawing of the initial state of the zipper background picture
        val mSrcRectZipperBg = Rect(0, 0, mBitmapZipperBg.width, mBitmapZipperBg.height)
        val mDestRectZipperBg = Rect(
            0,
            0,
            wSize.toInt(),
            hSize.toInt()
        )
        canvas.drawBitmap(mBitmapZipperBg, mSrcRectZipperBg, mDestRectZipperBg, mPaint)
        //Override the drawing of the initial state of the picture
        val mSrcRectZipperMask = Rect(0, 0, mBitmapZipperMask.width, mBitmapZipperMask.height)
        val mDestRectZipperMask = Rect(
            0,
            INIT_HEIGHT_INT - mBitmapZipperMask.height,
            mBitmapZipperMask.width,
            INIT_HEIGHT_INT
        )
        canvas.drawBitmap(mBitmapZipperMask, mSrcRectZipperMask, mDestRectZipperMask, mPaintMask)
        //Drawing of the initial state of the picture of the left zipper
        val mSrcRectZipperLeft = Rect(0, 0, mBitmapZipperLeft.width, INIT_HEIGHT_INT)
        val mDestRectZipperLeft = Rect(
            (wSize / 2 - (INIT_HEIGHT_DOUBLE * mBitmapZipperLeft.width / mBitmapZipperLeft.height + ZIPPER_SCALE * wZipper)).toInt(),
            0,
            (wSize / 2 - (INIT_HEIGHT_DOUBLE * mBitmapZipperLeft.width / mBitmapZipperLeft.height + ZIPPER_SCALE * wZipper) + mBitmapZipperLeft.width).toInt(),
            INIT_HEIGHT_INT
        )
        canvas.drawBitmap(mBitmapZipperLeft, mSrcRectZipperLeft, mDestRectZipperLeft, mPaint)

        //Drawing of the initial state of the picture of the right zipper
        val mSrcRectZipperRight = Rect(0, 0, mBitmapZipperRight.width, INIT_HEIGHT_INT)
        val mDestRectZipperRight = Rect(
            (wSize / 2 + (INIT_HEIGHT_DOUBLE * mBitmapZipperRight.width / mBitmapZipperRight.height + ZIPPER_SCALE * wZipper) - mBitmapZipperRight.width).toInt(),
            0,
            (wSize / 2 + (INIT_HEIGHT_DOUBLE * mBitmapZipperRight.width / mBitmapZipperRight.height + ZIPPER_SCALE * wZipper)).toInt(),
            INIT_HEIGHT_INT
        )
        canvas.drawBitmap(mBitmapZipperRight, mSrcRectZipperRight, mDestRectZipperRight, mPaint)

        //drawingOfTheInitialStateOfTheZipperPicture
        canvas.drawBitmap(
            mBitmapZipper,
            (wSize / 2 - mBitmapZipper.width / 2).toFloat(),
            0f,
            mPaint
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        xTouch = event.x.toDouble()
        yTouch = event.y.toDouble()
        Log.i("xTouch:", xTouch.toString())
        Log.i("yTouch:", yTouch.toString())
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                if ((xTouch > (wSize / 2 - mBitmapZipper.width / 2))
                    && (xTouch < (wSize / 2 + mBitmapZipper.width / 2))
                    && (yTouch > 0)
                    && (yTouch < mBitmapZipper.height)
                ) {
                    isTouch = true
                    moveY = yTouch
                }
                if (isTouch) {
                    invalidate()
                }
            }

            MotionEvent.ACTION_MOVE -> if (isTouch) {
                invalidate()
            }

            MotionEvent.ACTION_UP -> {
                isTouch = false
                invalidate()
            }
        }
        return true
    }

    companion object {
        private const val ZIPPER_BG_WIDTH = 480.0
        private const val ZIPPER_BG_HEIGHT = 845.0
        private const val ZIPPER_MASK_WIDTH = 480.0
        private const val ZIPPER_MASK_HEIGHT = 1100.0
        private const val BG_WIDTH = 640.0
        private const val BG_HEIGHT = 1136.0
        private const val ZIPPER_WIDTH = 38.0
        private const val ZIPPER_LEFT_WIDTH = 458.0
        private const val ZIPPER_LEFT_HEIGHT = 1100.0
        private const val ZIPPER_LEFT_WIDTH_NO_ZIPPER = 401.0
        private const val LEFT_ZIPPER_WIDTH = 35.0
        private const val INIT_HEIGHT_INT = 50
        private const val INIT_HEIGHT_DOUBLE = 50.0
        private const val ZIPPER_SCALE = 1.32
    }
}
