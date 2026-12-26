package com.nuvio.app.features.player

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.media.AudioManager
import androidx.activity.ComponentActivity
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.widget.Toast
import com.nuvio.app.features.settings.NuvioPlusSettingsRepository
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.roundToInt

@Composable
actual fun LockPlayerToLandscape() {
    val activity = LocalContext.current.findActivity() ?: return
    if (!activity.shouldForceLandscapePlayer()) return

    DisposableEffect(activity) {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        onDispose {
            // Not the previous value: if Android killed the app during playback, that is this lock itself.
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

@Composable
actual fun FullscreenPlayerDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        HidePlayerSystemBars()
        content()
    }
}

@Composable
actual fun HidePlayerSystemBars() {
    val activity = LocalContext.current.findActivity() ?: return
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: activity.window

    DisposableEffect(window) {
        val decorView = window.decorView
        val controller = WindowCompat.getInsetsController(window, decorView)
        val previousBehavior = controller.systemBarsBehavior
        val observer = decorView.viewTreeObserver
        val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            if (hasFocus) controller.hide(WindowInsetsCompat.Type.systemBars())
        }

        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        observer.addOnWindowFocusChangeListener(focusListener)

        onDispose {
            val activeObserver = if (observer.isAlive) observer else decorView.viewTreeObserver
            activeObserver.removeOnWindowFocusChangeListener(focusListener)
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = previousBehavior
        }
    }
}

@Composable
actual fun EnterImmersivePlayerMode(keepScreenAwake: Boolean) = Unit

@Composable
actual fun ManagePlayerPictureInPicture(
    isPlaying: Boolean,
    videoSize: IntSize,
) {
    val activity = LocalContext.current.findActivity() ?: return

    DisposableEffect(activity) {
        onDispose {
            PlayerPictureInPictureManager.clearSession(activity)
        }
    }

    SideEffect {
        PlayerPictureInPictureManager.updateSession(
            activity = activity,
            isActive = true,
            isPlaying = isPlaying,
            videoSize = videoSize,
        )
    }
}

@Composable
actual fun rememberIsInPictureInPicture(): Boolean {
    val context = LocalContext.current
    val activity = context.findActivity() ?: return false
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
    val componentActivity = activity as? ComponentActivity ?: return false
    var pipState by remember(activity) { mutableStateOf(componentActivity.isInPictureInPictureMode) }
    DisposableEffect(componentActivity) {
        val listener = Consumer<PictureInPictureModeChangedInfo> { info ->
            pipState = info.isInPictureInPictureMode
        }
        componentActivity.addOnPictureInPictureModeChangedListener(listener)
        onDispose {
            componentActivity.removeOnPictureInPictureModeChangedListener(listener)
        }
    }
    return pipState
}

@Composable
internal actual fun rememberPlatformPlayerGestureController(): PlayerGestureController? {
    val context = LocalContext.current
    val activity = context.findActivity() ?: return null
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return null

    val controller = remember(activity, audioManager) {
        AndroidPlayerGestureController(
            activity = activity,
            audioManager = audioManager,
        )
    }

    DisposableEffect(controller) {
        val volumeReceiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                if (intent?.action != VOLUME_CHANGED_ACTION) return
                val streamType = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1)
                if (streamType == AudioManager.STREAM_MUSIC) {
                    controller.syncWithSystemVolume()
                }
            }
        }
        val registered = runCatching {
            ContextCompat.registerReceiver(
                activity,
                volumeReceiver,
                IntentFilter(VOLUME_CHANGED_ACTION),
                ContextCompat.RECEIVER_EXPORTED,
            )
            true
        }.getOrDefault(false)
        onDispose {
            if (registered) {
                runCatching { activity.unregisterReceiver(volumeReceiver) }
            }
            AndroidPlayerVolumeBoost.reset()
            controller.restoreBrightness()
        }
    }

    return controller
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

private fun Activity.shouldForceLandscapePlayer(): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInMultiWindowMode) return false
    return true
}

private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
private const val BRIGHTNESS_HAPTIC_STEPS = 20
private const val VOLUME_BOOST_HAPTIC_STEPS = 20

internal class AndroidPlayerGestureController(
    private val activity: Activity,
    private val audioManager: AudioManager,
) : PlayerGestureController {
    private val originalBrightness = activity.window.attributes.screenBrightness
    private var brightnessRestored = false

    private var lastBrightnessHapticStep = -1

    private fun performStrongHapticTick() {
        activity.window.decorView.performHapticFeedback(
            HapticFeedbackConstants.LONG_PRESS,
            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING,
        )
    }

    override fun currentBrightness(): Float {
        val windowValue = activity.window.attributes.screenBrightness
        val value = if (windowValue in 0f..1f) {
            windowValue.coerceIn(0f, 1f)
        } else {
            readSystemBrightness()
        }
        lastBrightnessHapticStep = (value * BRIGHTNESS_HAPTIC_STEPS).roundToInt()
        return value
    }

    override fun setBrightness(level: Float): Float {
        val target = level.coerceIn(0f, 1f)
        val attributes = activity.window.attributes
        attributes.screenBrightness = target
        activity.window.attributes = attributes
        val step = (target * BRIGHTNESS_HAPTIC_STEPS).roundToInt()
        if (lastBrightnessHapticStep != -1 && step != lastBrightnessHapticStep) {
            performStrongHapticTick()
        }
        lastBrightnessHapticStep = step
        return target
    }

    override fun currentVolume(): PlayerAudioLevel {
        val maxVolume =
            audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val currentVolume =
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVolume)
        val systemFraction = currentVolume.toFloat() / maxVolume.toFloat()

        // If hardware volume was lowered below max, clear any stale software boost.
        if (currentVolume < maxVolume) {
            AndroidPlayerVolumeBoost.setFraction(systemFraction)
            return PlayerAudioLevel(
                fraction = systemFraction,
                isMuted = currentVolume == 0,
            )
        }

        val boostedFraction = AndroidPlayerVolumeBoost.fraction
        if (boostedFraction > 1f) {
            return PlayerAudioLevel(
                fraction = boostedFraction,
                isMuted = false,
            )
        }

        AndroidPlayerVolumeBoost.setFraction(systemFraction)
        return PlayerAudioLevel(
            fraction = systemFraction,
            isMuted = false,
        )
    }

    private var lastPassthroughHintMs = 0L
    private var lastBoostHapticStep = -1

    override fun setVolume(level: Float): PlayerAudioLevel {
        if (!level.isFinite()) return currentVolume()
        NuvioPlusSettingsRepository.ensureLoaded()
        val plusSettings = NuvioPlusSettingsRepository.state.value
        val previousFraction = AndroidPlayerVolumeBoost.fraction
        val maxAllowedFraction = plusSettings.maxVolumeBoostFraction
        val requestedFraction = level.coerceIn(0f, maxAllowedFraction)
        val maxVolume =
            audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val currentVolume =
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVolume)
        val targetSystemFraction = requestedFraction.coerceAtMost(1f)
        val targetVolume =
            (targetSystemFraction * maxVolume.toFloat())
                .roundToInt()
                .coerceIn(0, maxVolume)

        var didHaptic = false
        if (targetVolume != currentVolume) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVolume, 0)
            performStrongHapticTick()
            didHaptic = true
        }
        AndroidPlayerVolumeBoost.setFraction(requestedFraction)

        val boostStep = if (requestedFraction > 1f) {
            (requestedFraction * VOLUME_BOOST_HAPTIC_STEPS).roundToInt()
        } else {
            -1
        }
        if (!didHaptic && boostStep != -1 && lastBoostHapticStep != -1 && boostStep != lastBoostHapticStep) {
            performStrongHapticTick()
            didHaptic = true
        }
        lastBoostHapticStep = boostStep

        if (!didHaptic && plusSettings.volumeHapticAt100 && maxAllowedFraction > 1f) {
            val crossedUp = previousFraction <= 1f && requestedFraction > 1f
            val crossedDown = previousFraction > 1f && requestedFraction <= 1f
            if (crossedUp || crossedDown) {
                performStrongHapticTick()
            }
        }

        if (
            plusSettings.passthroughBoostHintEnabled &&
            requestedFraction > 1f &&
            AndroidPlayerVolumeBoost.isPassthroughAudioActive
        ) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastPassthroughHintMs > 4000L) {
                lastPassthroughHintMs = now
                Toast.makeText(
                    activity,
                    "Boost unavailable for passthrough audio",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }

        return PlayerAudioLevel(
            fraction = requestedFraction,
            isMuted = requestedFraction == 0f,
        )
    }

    fun syncWithSystemVolume() {
        val maxVolume =
            audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val currentVolume =
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVolume)
        if (currentVolume < maxVolume && AndroidPlayerVolumeBoost.fraction > 1f) {
            AndroidPlayerVolumeBoost.setFraction(currentVolume.toFloat() / maxVolume.toFloat())
        }
    }

    fun restoreBrightness() {
        if (brightnessRestored) return
        brightnessRestored = true

        val attributes = activity.window.attributes
        attributes.screenBrightness = when {
            originalBrightness < 0f -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            else -> originalBrightness.coerceIn(0f, 1f)
        }
        activity.window.attributes = attributes
    }

    private fun readSystemBrightness(): Float =
        runCatching {
            Settings.System.getInt(
                activity.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
            )
        }.getOrDefault(127)
            .coerceIn(0, 255)
            .toFloat() / 255f
}
