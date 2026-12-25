package fr.notai.caffeine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.NumberPicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** Uses the Redmi A5's screen size. Pictures land in app/build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h820dp-xhdpi")
class ScreensTest {
    private val app = RuntimeEnvironment.getApplication()
    private val settings = Settings(app)

    private fun open(): MainActivity = Robolectric.setupActivity(MainActivity::class.java).also { settle() }
    private fun openPopup(): PopupActivity = Robolectric.setupActivity(PopupActivity::class.java).also { settle() }
    private fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    private fun startedMinutes(): Long? = shadowOf(app).nextStartedService?.let {
        val endsAt = it.getLongExtra("endsAt", 0)
        if (endsAt == 0L) 0 else Math.ceilDiv(endsAt - android.os.SystemClock.elapsedRealtime(), MINUTE_MS)
    }

    private fun picture(view: View, name: String) {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `popup starts the time that was tapped`() {
        for ((id, minutes) in listOf(
            R.id.minutes_5 to 5L, R.id.minutes_15 to 15L, R.id.minutes_30 to 30L,
            R.id.minutes_60 to 60L, R.id.no_limit to 0L,
        )) {
            val popup = openPopup()
            popup.findViewById<View>(id).performClick()
            assertEquals(minutes, startedMinutes())
            settle()
            assertTrue(popup.isFinishing)
        }
    }

    @Test
    fun `popup starts a custom time and remembers it`() {
        val popup = openPopup()
        val button = popup.findViewById<Button>(R.id.minutes_5)
        val before = IntArray(2).also(button::getLocationOnScreen)
        picture(popup.window.decorView, "popup")

        popup.findViewById<View>(R.id.custom).performClick()
        settle()
        val after = IntArray(2).also(button::getLocationOnScreen)
        assertEquals("buttons must not move", before.toList(), after.toList())
        picture(popup.window.decorView, "popup-custom")
        assertNull(startedMinutes())

        popup.findViewById<NumberPicker>(R.id.hours).value = 2
        popup.findViewById<NumberPicker>(R.id.minutes).value = 10
        popup.findViewById<View>(R.id.start).performClick()
        assertEquals(130L, startedMinutes())
        assertEquals(130, settings.customMinutes)
    }

    @Test
    fun `tapping outside closes the popup without starting`() {
        val popup = openPopup()
        popup.findViewById<View>(R.id.outside).performClick()
        settle()
        assertTrue(popup.isFinishing)
        assertNull(startedMinutes())
    }

    @Test
    fun `app saves the normal tap time`() {
        assertEquals(NO_LIMIT, settings.tapMinutes)
        val main = open()
        assertTrue(main.findViewById<View>(R.id.no_limit).isSelected)
        picture(main.window.decorView, "app")
        main.findViewById<View>(R.id.minutes_30).performClick()
        assertEquals(30, settings.tapMinutes)
    }

    @Test
    fun `app saves a custom normal tap time`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val main = controller.get()
        main.findViewById<View>(R.id.custom).performClick()
        assertEquals("saved without leaving the app", 45, settings.tapMinutes)
        main.findViewById<NumberPicker>(R.id.hours).value = 1
        main.findViewById<NumberPicker>(R.id.minutes).value = 20
        controller.pause()
        assertEquals(80, settings.tapMinutes)

        assertTrue(open().findViewById<View>(R.id.custom).isSelected)
    }

    @Test
    @Config(qualifiers = "+night")
    fun `dark screens`() {
        picture(open().window.decorView, "app-dark")
        val popup = openPopup()
        popup.findViewById<View>(R.id.custom).performClick()
        settle()
        picture(popup.window.decorView, "popup-dark")
    }
}
