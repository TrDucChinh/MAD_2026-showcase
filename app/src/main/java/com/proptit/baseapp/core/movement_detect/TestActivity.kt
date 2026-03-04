package com.proptit.baseapp.core.movement_detect

import android.content.Context
import android.hardware.SensorEvent
import android.hardware.camera2.CameraManager
import android.media.MediaPlayer
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.proptit.baseapp.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class TestActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_test)

        GlobalData.getInstance()?.init(applicationContext)
        MovementDetector.getInstance()?.addListener(object : MovementDetector.Listener {
            override fun onMotionDetected(event: SensorEvent, acceleration: Float) {
                findViewById<TextView>(R.id.text).setText(
                    "Acceleration: [" + String.format(
                        "%.3f",
                        event.values[0]
                    ) + "," + String.format("%.3f", event.values[1]) + "," + String.format(
                        "%.3f",
                        event.values[2]
                    ) + "] " + String.format("%.3f", acceleration)
                )

                if (acceleration > 6) {
                    discoFlashLight()
                    ringtone()
                }
            }
        })

        findViewById<Button>(R.id.unregister).setOnClickListener {
            MovementDetector.getInstance()?.stop()
            stopFlash()
        }
        findViewById<Button>(R.id.register).setOnClickListener {
            MovementDetector.getInstance()?.start()
        }
    }

    private var job: Job? = null
    private fun discoFlashLight() {
        try {
            val cameraManager =
                this.applicationContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            var time = 300
            val cameraId = cameraManager.cameraIdList[0]
            stopFlash()
            job = lifecycleScope.launch(Dispatchers.IO) {
                var step = 10
                while (step > 0) {
                    cameraManager.setTorchMode(cameraId, true)
                    delay(10)
                    cameraManager.setTorchMode(cameraId, false)
                    delay(time.toLong())
                    step--
                }
            }
        } catch (ex: Exception) {
            Toast.makeText(this.applicationContext, "no flash", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopFlash() {
        try {
            val cameraManager =
                this.applicationContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cameraManager.setTorchMode(cameraManager.cameraIdList[0], false)
            job?.cancel()
        } catch (ex: Exception) {
            Toast.makeText(this.applicationContext, "no flash", Toast.LENGTH_SHORT).show()
        }
    }

    private var mediaPlayer: MediaPlayer? = null
    private fun ringtone() {
        try {
            mediaPlayer = MediaPlayer.create(applicationContext, Settings.System.DEFAULT_RINGTONE_URI)
            mediaPlayer?.setVolume(100F, 100F)
            mediaPlayer?.isLooping = false
            mediaPlayer?.start()
        } catch (e: Exception) {
            Toast.makeText(applicationContext, "no ringtone", Toast.LENGTH_SHORT)
                .show()
        }
    }
}
