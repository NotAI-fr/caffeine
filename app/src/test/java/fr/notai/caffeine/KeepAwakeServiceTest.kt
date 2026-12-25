package fr.notai.caffeine

import android.content.Intent
import android.os.Looper
import android.os.PowerManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowPowerManager
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class KeepAwakeServiceTest {
    private val app = RuntimeEnvironment.getApplication()
    private val controller = Robolectric.buildService(KeepAwakeService::class.java).create()
    private val service = controller.get()

    /** Does what Android does after [KeepAwakeService.start]. */
    private fun start(minutes: Int) {
        KeepAwakeService.start(app, minutes)
        service.onStartCommand(shadowOf(app).nextStartedService, 0, 1)
    }

    private val lock get() = ShadowPowerManager.getLatestWakeLock()
    private val askedToStop get() = shadowOf(service).isStoppedBySelf

    @Test
    fun `no limit holds the screen on until stopped`() {
        start(NO_LIMIT)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofHours(30))
        assertTrue(lock.isHeld)
        assertFalse(askedToStop)
        assertNull(KeepAwakeService.session!!.leftMs)

        controller.destroy()
        assertFalse(lock.isHeld)
        assertNull(KeepAwakeService.session)
    }

    @Test
    fun `a timer stops at its end, not before`() {
        start(5)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(299))
        assertFalse(askedToStop)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertTrue(askedToStop)
    }

    @Test
    fun `a new time replaces the old one`() {
        start(5)
        start(30)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(29))
        assertFalse(askedToStop)
        assertEquals(1, minutesLeft(KeepAwakeService.session!!.leftMs!!))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(1))
        assertTrue(askedToStop)
    }

    @Test
    fun `screen off turns it off`() {
        start(NO_LIMIT)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(askedToStop)
    }

    @Test
    fun `a restart with the screen off stays off`() {
        shadowOf(app.getSystemService(PowerManager::class.java)).turnScreenOn(false)
        start(NO_LIMIT)
        assertTrue(askedToStop)
        assertNull(KeepAwakeService.session)
    }

    @Test
    fun `a restart after the time ran out stays off`() {
        KeepAwakeService.start(app, 5)
        val old = shadowOf(app).nextStartedService
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(6))
        service.onStartCommand(old, 0, 1)
        assertTrue(askedToStop)
        assertNull(KeepAwakeService.session)
    }

    @Test
    fun `it runs in the foreground`() {
        start(5)
        assertNotNull(shadowOf(service).lastForegroundNotification)
    }
}
