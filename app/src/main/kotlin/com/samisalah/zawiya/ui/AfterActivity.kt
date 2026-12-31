package com.samisalah.zawiya.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.window.OnBackInvokedDispatcher
import com.samisalah.zawiya.core.Adhkar
import com.samisalah.zawiya.core.Hours
import com.samisalah.zawiya.core.Prayer
import com.samisalah.zawiya.core.Saying
import com.samisalah.zawiya.core.Say
import com.samisalah.zawiya.core.t
import com.samisalah.zawiya.guard.AfterPrayer

/** Right after a prayer: the adhkar, one tap away. It asks once, and going back or home is an answer too. */
class AfterActivity : Activity() {
    private lateinit var all: LinearLayout

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        all = ShutColumn(this).apply { layoutDirection = if (RTL) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR }
        setContentView(all)
        onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { finish() }
        draw(intent)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); draw(i) }

    private fun draw(i: Intent) {
        val x = Prayer.entries.firstOrNull { it.id == i.getStringExtra("prayer") } ?: return finish()
        val hour = Hours.of(x.id); val ink = Skin.of(hour.inside); val own = AfterPrayer.own(this)
        all.removeAllViews(); all.setBackgroundColor(ink.bg)
        all.put(ArchHead(this, ink, x.id, minOf(300, resources.configuration.screenHeightDp * 3 / 8), statusTop(), hour).apply { line = t("May Allah accept it.") })
        val page = col().apply { pad(dp(24), dp(18), dp(24), dp(24)) }
        all.put(ScrollView(this).apply { isVerticalScrollBarEnabled = false; isFillViewport = true; clipToPadding = false; addView(page)
            setOnApplyWindowInsetsListener { v, w -> v.setPadding(0, 0, 0, w.getInsets(WindowInsets.Type.systemBars()).bottom); w } }, 0, LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        page.put(title(t("Adhkar after {0}", x.label), ink, 30f).centred())
        page.put(body(Say.stop(t(if (own == null && AfterPrayer.long(x.id)) "Longer than after the other prayers" else "About 5 minutes")), ink, 17f).centred(), 6)
        page.put(choice(if (own == null) "Read them now" else t("Open {0}", appName(this, own)), ink, true, Pic.BEADS) { go(x.id) }, 20)
        page.put(link("Not now", ink) { AfterPrayer.clear(this); finish() }.apply { gravity = Gravity.CENTER; minWidth = dp(48) }, 8, LinearLayout.LayoutParams.WRAP_CONTENT)
        (page.getChildAt(page.childCount - 1).layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER_HORIZONTAL
        // the first of them, to begin with right here
        Adhkar.sets.first { it.id == "after" }.all.first().let { y -> page.put(col { saying(Saying(y.ar, y.en, y.cite), ink) }, 22) }
    }

    private fun go(prayer: String) { AfterPrayer.read(); try { startActivity(AfterPrayer.open(this, prayer)) } catch (e: Exception) { }; finish() }
}
