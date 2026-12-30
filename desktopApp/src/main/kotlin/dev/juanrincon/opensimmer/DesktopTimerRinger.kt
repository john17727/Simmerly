package dev.juanrincon.opensimmer

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asStringSuspend
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookTimerRinger
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.SystemTray
import java.awt.Taskbar
import java.awt.TrayIcon
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import kotlin.time.Duration.Companion.minutes

/**
 * A finished timer on desktop: the sound, a system notification, and a nudge from the dock or
 * taskbar. Each is on its own, so a computer without speakers or a notification area still gets
 * the others.
 */
class DesktopTimerRinger(private val scope: CoroutineScope) : CookTimerRinger {

    private val clips = ConcurrentHashMap<String, Clip>()
    private val trayIcons = ConcurrentHashMap<String, TrayIcon>()

    override suspend fun ring(timer: CookTimerUi) {
        val title = UiText.Resource(StringKey.TimerFinishedTitle).asStringSuspend()
        val label = timer.label.asStringSuspend()
        withContext(Dispatchers.IO) {
            runCatching { play(timer.id) }
            if (isLinux) runCatching { notifyLinux(title, label) }
        }
        withContext(Dispatchers.Main) {
            if (!isLinux) runCatching { notifyFromTray(timer.id, title, label) }
            runCatching { nudge() }
        }
    }

    override fun silence(timerId: String) {
        clips.remove(timerId)?.let { clip ->
            clip.stop()
            clip.close()
        }
        removeTrayIcon(timerId)
    }

    private fun play(timerId: String) {
        val file = checkNotNull(javaClass.getResource("/cook_timer.wav"))
        val clip = AudioSystem.getClip()
        AudioSystem.getAudioInputStream(file).use(clip::open)
        clips.put(timerId, clip)?.close()
        clip.start()
    }

    /** Java's tray doesn't reach most Linux desktops; this command comes with nearly all of them. */
    private fun notifyLinux(title: String, label: String) {
        ProcessBuilder("notify-send", "--app-name=OpenSimmer", "--urgency=critical", "--", title, label)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .start()
    }

    /** Java can only notify from an icon in the tray, so one is there for as long as the message is. */
    private fun notifyFromTray(timerId: String, title: String, label: String) {
        if (!SystemTray.isSupported()) return
        val icon = TrayIcon(ImageIO.read(javaClass.getResource("/opensimmer_icon.png")), "OpenSimmer")
        icon.isImageAutoSize = true
        SystemTray.getSystemTray().add(icon)
        trayIcons[timerId] = icon
        icon.displayMessage(title, label, TrayIcon.MessageType.NONE)
        scope.launch {
            delay(TRAY_ICON_TIME)
            removeTrayIcon(timerId)
        }
    }

    private fun removeTrayIcon(timerId: String) {
        val icon = trayIcons.remove(timerId) ?: return
        scope.launch(Dispatchers.Main) { SystemTray.getSystemTray().remove(icon) }
    }

    private fun nudge() {
        if (!Taskbar.isTaskbarSupported()) return
        val taskbar = Taskbar.getTaskbar()
        if (taskbar.isSupported(Taskbar.Feature.USER_ATTENTION)) taskbar.requestUserAttention(true, false)
    }

    private companion object {
        val TRAY_ICON_TIME = 1.minutes
        val isLinux = System.getProperty("os.name").startsWith("Linux", ignoreCase = true)
    }
}
