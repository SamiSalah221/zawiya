import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Kind
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.ui.AskActivity
import com.samisalah.zawiya.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** Nothing takes away what someone is in the middle of typing. */
class TypingTest : Phone() {
    private fun ask(pkg: String, mode: String = AskActivity.OPEN) = Intent(RuntimeEnvironment.getApplication(), AskActivity::class.java).putExtra("pkg", pkg).putExtra("mode", mode)
    private fun Activity.box() = find(window.decorView) { it is EditText } as EditText?

    /** A texting app often says it opened two or three times. */
    @Test fun theNameStaysWhenTheAppOpensAgain() {
        val c = Robolectric.buildActivity(AskActivity::class.java, ask("com.whatsapp")).setup(); val a = c.get(); val box = a.box()!!; a.type("Mari")
        repeat(3) { c.pause().newIntent(ask("com.whatsapp")).resume(); settle(); assertSame("the same box, so the keyboard stays", box, a.box()); assertEquals("Mari", a.box()!!.text.toString()) }
        a.type("Mariam"); a.press("Start, ${Kind.TEXT.budgetMin} minutes"); assertEquals("Mariam", Engine.live?.who)
    }

    @Test fun theNameStaysWhenTheScreenWentOff() {
        val c = Robolectric.buildActivity(AskActivity::class.java, ask("com.whatsapp")).setup(); val a = c.get(); a.type("Mari"); c.pause().stop()
        c.restart().newIntent(ask("com.whatsapp")).start().resume(); settle(); assertEquals("Mari", a.box()!!.text.toString())
        val b = Bundle(); c.pause().saveInstanceState(b); val again = Robolectric.buildActivity(AskActivity::class.java, ask("com.whatsapp")).setup(b).get(); assertEquals("and when the phone turns on its side", "Mari", again.box()!!.text.toString())
    }

    @Test fun anotherAppIsAnotherQuestion() {
        val c = Robolectric.buildActivity(AskActivity::class.java, ask("com.whatsapp")).setup(); val a = c.get(); val box = a.box(); a.type("Mari")
        c.pause().newIntent(ask("org.telegram.messenger")).resume(); settle(); assertNotSame(box, a.box()); assertEquals("a name for one app isn't for the next", "", a.box()?.text?.toString().orEmpty())
    }

    /** The one watching the phone doesn't ask what is already being asked. */
    @Test fun itIsAskedOnce() {
        AskActivity.up = null // other tests leave the question on the screen
        val s = Robolectric.buildService(GuardService::class.java).get(); val m = GuardService::class.java.getDeclaredMethod("ask", String::class.java, String::class.java).apply { isAccessible = true }
        fun asked(mode: String = AskActivity.OPEN): Intent? { App.fixedNow = App.now() + 3_000; m.invoke(s, "com.whatsapp", mode); return shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity }
        assertNotNull("the first time", asked()); val c = Robolectric.buildActivity(AskActivity::class.java, ask("com.whatsapp")).setup()
        assertNull("it's on the screen", asked()); assertNotNull("a different question still comes", asked(AskActivity.SCROLLING))
        c.pause(); assertNotNull("he went back to the app without answering", asked())
    }

    /** Going to copy a link and coming back. */
    @Test fun aBoxOnAPageKeepsItsWords() {
        App.prefs.liveOff = true
        val c = Robolectric.buildActivity(MainActivity::class.java, Intent(RuntimeEnvironment.getApplication(), MainActivity::class.java).putExtra("tab", MainActivity.APPS)).setup(); val a = c.get(); a.open("iqamah"); settle()
        val box = a.box()!!; box.requestFocus(); a.type("mymasjid.org"); c.pause().stop().restart().start().resume(); settle(); assertSame(box, a.box()); assertEquals("mymasjid.org", a.box()!!.text.toString())
        c.pause().newIntent(Intent().putExtra("tab", MainActivity.DAY)).resume(); settle(); assertNull("a widget still goes where it says", find(a.window.decorView) { it is EditText && it.visibility == View.VISIBLE })
    }
}
