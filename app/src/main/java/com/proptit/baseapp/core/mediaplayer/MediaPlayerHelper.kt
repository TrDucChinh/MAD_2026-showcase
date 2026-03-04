package com.proptit.baseapp.core.mediaplayer

import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.proptit.baseapp.api.FileDownloader
import com.proptit.baseapp.ultis.Constants.it
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class MediaPlayerHelper @Inject constructor(
    @ApplicationContext val context: Context,
    private val downloader: FileDownloader
) {
    private var tag = this.javaClass.simpleName
    private val mediaPlayer by lazy {
        MediaPlayer().apply {
            setOnPreparedListener {
                resumeMediaPlayer()
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var runnable: Runnable? = null
    private var lifecycle: Lifecycle? = null
    private var autoPauseOrPlay = false

    fun bindLifecycle(lifecycle: Lifecycle) {
        this.lifecycle = lifecycle
        lifecycle.addObserver(object : LifecycleEventObserver {
            override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
                when (event) {
                    Lifecycle.Event.ON_DESTROY -> {
                        Log.d(tag, "MediaPLayer Released")
                        releaseMedia()
                    }

                    Lifecycle.Event.ON_PAUSE -> {
                        Log.d(tag, "MediaPLayer Paused")
                        pauseMediaPlayer()
                        autoPauseOrPlay = mediaPlayer.isPlaying
                    }

                    Lifecycle.Event.ON_START -> {
                        Log.d(tag, "MediaPLayer Resumed")
                        if (autoPauseOrPlay) {
                            resumeMediaPlayer()
                        }
                    }

                    else -> {}
                }
            }
        })
    }

    suspend fun downloadAndPlayAudio(
        url: String,
        isLooping: Boolean = false,
        duration: Int? = null,
        volume: Int? = null,
        onStart: () -> Unit = {},
        onSuccess: (File) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        withContext(Dispatchers.IO) {
            downloader.downloadFile(
                url,
                onStart = {
                    Log.d(tag, "start downloading")
                    onStart.invoke()
                },
                onSuccess = {file ->
                    Log.d(tag, "download success")
                    onSuccess.invoke(file)
                    playAudio(
                        it,
                        isLooping = isLooping,
                        duration = duration,
                        volume = volume
                    )
                },
                onError = {
                    Log.d(tag, "download failed: $it")
                    onError.invoke(it)
                }
            )
        }

    }

    fun playAudio(
        url: String, isLooping: Boolean = false,
        duration: Int? = null,
        volume: Int? = null,
        onPlayComplete: () -> Unit = {}
    ) {
        playAudio<String>(url, isLooping, duration, volume, onPlayComplete)
    }

    fun playAudio(
        file: File,
        isLooping: Boolean = false,
        duration: Int? = null,
        volume: Int? = null,
        onPlayComplete: () -> Unit = {}
    ) {
        playAudio<File>(file, isLooping, duration, volume, onPlayComplete)
    }

    fun playAudio(
        uri: Uri, isLooping: Boolean = false,
        duration: Int? = null,
        volume: Int? = null,
        onPlayComplete: () -> Unit = {}
    ) {
        playAudio<Uri>(uri, isLooping, duration, volume, onPlayComplete)
    }

    /**
     * @param data: can be: url, Uri, File*/
    private fun <T> playAudio(
        data: T?,
        isLooping: Boolean = false,
        duration: Int? = null,
        volume: Int? = null,
        onPlayComplete: () -> Unit = {}
    ) {
        data ?: return
        lifecycle ?: kotlin.run {
            Toast.makeText(context, "You must call bindLifecycle first", Toast.LENGTH_SHORT).show()
            return
        }
        killMediaPlayer()
        mediaPlayer.isLooping = isLooping

        if (volume != null) {
            updateVolume(volume)
        }
        runnable?.let { handler.removeCallbacks(it) }
        duration?.let {
            handler.postDelayed({
                killMediaPlayer()
            }, duration.toLong())
        }
        mediaPlayer.reset()
        when (data) {
            is String -> {
                mediaPlayer.setDataSource(context, Uri.parse(data))
                Log.d(tag, "playAudio Url:= $data")
            }

            is Uri -> {
                mediaPlayer.setDataSource(context, data)
                Log.d(tag, "playAudio Uri:= $data")
            }

            is File -> {
                mediaPlayer.setDataSource(data.absolutePath)
                Log.d(tag, "playAudio File:= ${data.absolutePath}")
            }
        }
        mediaPlayer.setOnCompletionListener {
            onPlayComplete.invoke()
        }
        mediaPlayer.prepareAsync()
    }

    fun updateVolume(volume: Int) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager?
        val maxVolume = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 100
        val minVolume = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            audioManager?.getStreamMinVolume(AudioManager.STREAM_MUSIC) ?: 0
        } else {
            0
        }
        val normalizedMinMax =
            (volume.toFloat() / 100 * (maxVolume - minVolume) + minVolume).toInt()
        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, normalizedMinMax, 0)
    }

    fun killMediaPlayer() {
        Log.d(tag, "killMediaPlayer: ")
        runnable?.let { handler.removeCallbacks(it) }
        try {
            mediaPlayer.stop()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun pauseMediaPlayer() {
        if (mediaPlayer.isPlaying) {
            try {
                mediaPlayer.pause()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun resumeMediaPlayer() {
        if (!mediaPlayer.isPlaying) {
            try {
                mediaPlayer.start()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun releaseMedia() {
        try {
            mediaPlayer.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}