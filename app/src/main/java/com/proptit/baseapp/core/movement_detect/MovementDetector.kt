package com.proptit.baseapp.core.movement_detect

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log





class MovementDetector : SensorEventListener {

    protected val TAG = javaClass.simpleName


    private var sensorMan: SensorManager? = null
    private var accelerometer: Sensor? = null

    private val mGravity: FloatArray? = null
    private val mAccel = 0.0
    private val mAccelCurrent = 0.0
    private val mAccelLast = 0.0

    private val sensorRegistered = false

    companion object {
        private var mInstance: MovementDetector? = null
        fun getInstance(): MovementDetector? {
            if (mInstance == null) {
                mInstance = MovementDetector()
                mInstance?.init()
            }
            return mInstance
        }

    }

    //////////////////////
    private val mListeners: HashSet<Listener> = HashSet()

    private fun init() {
        sensorMan = GlobalData.getInstance()?.getContext()?.getSystemService(Context.SENSOR_SERVICE) as SensorManager?
        accelerometer = sensorMan?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    }

    fun start() {
        sensorMan?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_NORMAL)
    }

    fun stop() {
        sensorMan?.unregisterListener(this)
    }

    fun addListener(listener: Listener) {
        mListeners.add(listener)
    }


    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_LINEAR_ACCELERATION) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            val diff = Math.sqrt((x * x + y * y + z * z).toDouble()).toFloat()
            if (diff > 0.5) // 0.5 is a threshold, you can test it and change it
                Log.d(TAG, "Device motion detected!!!!")
            for (listener in mListeners) {
                listener.onMotionDetected(event, diff)
            }
        }

    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {

    }

    interface Listener {
        fun onMotionDetected(event: SensorEvent, acceleration: Float)
    }
}
