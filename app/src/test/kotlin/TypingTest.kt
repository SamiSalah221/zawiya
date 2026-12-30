import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.graphics.Insets
import android.os.Bundle
import android.os.PowerManager
import android.view.View
import android.view.WindowInsets
import android.widget.EditText
import android.widget.TextView
import com.samisalah.zawiya.App
import com.samisalah.zawiya.core.Kind
import com.samisalah.zawiya.core.Session
import com.samisalah.zawiya.guard.Engine
import com.samisalah.zawiya.guard.GuardService
import com.samisalah.zawiya.ui.AskActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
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

    /** An app that isn't on the list of chats: the name page comes back, not the first question. */
    @Test fun theNamePageComesBack() {
        val c = Robolectric.buildActivity(AskActivity::class.java, ask("com.instagram.android")).setup(); val a = c.get(); assertNull("it asks what first", a.box()); a.press("Texting someone"); a.type("Mari")
        c.pause().stop(); c.restart().newIntent(ask("com.instagram.android")).start().resume(); settle(); assertEquals("Mari", a.box()?.text?.toString())
        c.pause().newIntent(ask("com.instagram.android", AskActivity.AGAIN)).resume(); settle(); assertNull("a new question starts over", a.box())
    }

    /** Turned on its side, it's still about the app it was about. */
    @Test fun turningKeepsTheApp() {
        val c = Robolectric.buildActivity(AskActivity::class.java, ask("com.whatsapp")).setup(); c.pause().newIntent(ask("org.telegram.messenger", AskActivity.SITE)).resume(); settle()
        val b = Bundle(); c.pause().saveInstanceState(b); Robolectric.buildActivity(AskActivity::class.java, ask("com.whatsapp")).setup(b); assertEquals("org.telegram.messenger" to AskActivity.SITE, AskActivity.up)
    }

    /** Side by side with the app, a question left waiting doesn't stop the next one or the clock. */
    @Test fun sideBySideItAsksAgain() {
        val c = Robolectric.buildActivity(AskActivity::class.java, ask("com.whatsapp")).setup(); assertEquals("com.whatsapp" to AskActivity.OPEN, AskActivity.up); val a = c.get(); val box = a.box(); a.type("Mari")
        c.pause(); shadowOf(a).setInMultiWindowMode(true); c.resume(); assertNull(AskActivity.up); c.pause().newIntent(ask("com.whatsapp")).resume(); settle(); assertSame(box, a.box()); assertEquals("Mari", a.box()!!.text.toString())
    }

    /** A long list of names above the box used to leave it under the keyboard. */
    @Test fun theKeyboardDoesNotCoverTheName() {
        for (i in 1..8) App.store.addSession(Engine.day(), Session(Kind.TEXT, "Friend $i", "com.whatsapp", App.now() - i * 60_000L, 60))
        val a = Robolectric.buildActivity(AskActivity::class.java, ask("com.whatsapp")).setup().get(); settle(); val box = a.box()!!; val all = a.window.decorView; box.requestFocus()
        fun bottom(v: View) = IntArray(2).let { v.getLocationInWindow(it); it[1] + v.height }
        val keys = all.height * 2 / 5; assertTrue("it starts out under where the keyboard goes", bottom(box) > all.height - keys)
        all.dispatchApplyWindowInsets(WindowInsets.Builder().setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, keys)).build()); settle(); settle()
        val start = find(all) { it is TextView && it !is EditText && it.text.startsWith("Start") }!!
        assertTrue("the name is above the keyboard", bottom(box) <= all.height - keys && bottom(box) - box.height >= 0); assertTrue("and so is Start", bottom(start) <= all.height - keys); shot(a, "typing_keyboard")
    }

    @Test fun anotherAppIsAnotherQuestion() {
        val c = Robolectric.buildActivity(AskActivity::class.java, ask("com.whatsapp")).setup(); val a = c.get(); val box = a.box(); a.type("Mari")
        c.pause().newIntent(ask("org.telegram.messenger")).resume(); settle(); assertNotSame(box, a.box()); assertEquals("a name for one app isn't for the next", "", a.box()?.text?.toString().orEmpty())
    }

    /** Reading the question isn't time in the app behind it. */
    @Test fun waitingToAnswerIsNotTimeInTheApp() {
        val s = Robolectric.buildService(GuardService::class.java).get(); fun f(n: String) = GuardService::class.java.getDeclaredField(n).apply { isAccessible = true }
        f("power").set(s, App.app.getSystemService(PowerManager::class.java)); f("keyguard").set(s, App.app.getSystemService(KeyguardManager::class.java)); f("app").set(s, "com.whatsapp"); f("pendingAt").set(s, App.now()) // or it is saved and emptied at once
        val count = GuardService::class.java.getDeclaredMethod("count").apply { isAccessible = true }; @Suppress("UNCHECKED_CAST") val pending = f("pending").get(s) as Map<String, Int>
        fun after(secs: Long) { f("lastTick").set(s, App.now()); App.fixedNow = App.now() + secs * 1000; count.invoke(s) }
        AskActivity.up = null; after(5); assertEquals(5, pending["com.whatsapp"])
        AskActivity.up = "com.whatsapp" to AskActivity.OPEN; after(5); assertEquals("still five", 5, pending["com.whatsapp"]); AskActivity.up = null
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

    @Test fun aRedrawLeavesTheBarToTheKeyboard() {
        val a = main(); assertEquals(View.VISIBLE, a.bar.visibility)
        a.bar.visibility = View.GONE   // what the keyboard coming up does
        a.draw(true); assertEquals("still out of the way", View.GONE, a.bar.visibility)
        a.open("guide wudu"); a.back(); assertEquals("back once the guide closes", View.VISIBLE, a.bar.visibility)
    }
}
