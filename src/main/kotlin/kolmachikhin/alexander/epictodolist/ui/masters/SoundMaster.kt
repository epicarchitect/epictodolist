package kolmachikhin.alexander.epictodolist.ui.masters

import android.media.MediaPlayer
import android.util.Log
import androidx.annotation.FloatRange
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import kolmachikhin.alexander.epictodolist.logic.Core
import kolmachikhin.alexander.epictodolist.logic.Core.Companion.log
import kolmachikhin.alexander.epictodolist.logic.Core.Companion.with
import kolmachikhin.alexander.epictodolist.logic.sound.SoundLogic
import kolmachikhin.alexander.epictodolist.logic.sound.SoundLogic.Companion.getBackgroundSoundFilePath

class SoundMaster(private val activity: AppCompatActivity) {

    private var backgroundPlayer: MediaPlayer? = null
    private var backgroundPlaying = false
    private var backgroundVolume = 0.1f

    init {
        resetBackgroundPlayer()
        with(activity) { core: Core ->
            core.soundLogic.getBackgroundVolume().observe(activity) { value: Int ->
                val volume: Float = try {
                    value / 100f
                } catch (expected: Exception) {
                    Log.e("EpicTodoList", expected.message, expected)
                    0f
                }
                backgroundVolume = volume
                setPlayerVolume(backgroundPlayer, volume)
            }

            core.soundLogic.observer.addListener(SoundLogic.BACKGROUND_SOUND_UPDATED) {
                resetBackgroundPlayer()
            }
        }
    }

    private fun resetBackgroundPlayer() {
        try {
            backgroundPlayer?.release()
            backgroundPlayer =
                MediaPlayer.create(activity, getBackgroundSoundFilePath(activity).toUri())
            backgroundPlayer?.isLooping = true
            setPlayerVolume(backgroundPlayer, backgroundVolume)
            if (activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                playBackground()
            }
        } catch (expected: Throwable) {
            Log.e("EpicTodoList", expected.message, expected)
        }
    }

    fun playBackground() {
        try {
            if (!backgroundPlayer!!.isPlaying) {
                backgroundPlayer!!.start()
                backgroundPlaying = true
                log("SoundMaster::playBackground")
            }
        } catch (expected: Throwable) {
            Log.e("EpicTodoList", expected.message, expected)
        }
    }

    fun pauseBackground() {
        try {
            if (backgroundPlayer!!.isPlaying) {
                backgroundPlayer!!.pause()
                backgroundPlaying = false
                log("SoundMaster::pauseBackground")
            }
        } catch (expected: Throwable) {
            Log.e("EpicTodoList", expected.message, expected)
        }
    }

    private fun setPlayerVolume(
        player: MediaPlayer?,
        @FloatRange(from = 0.0, to = 1.0) volume: Float,
    ) {
        try {
            player!!.setVolume(volume, volume)
        } catch (expected: Exception) {
            Log.e("EpicTodoList", expected.message, expected)
        }
    }
}
