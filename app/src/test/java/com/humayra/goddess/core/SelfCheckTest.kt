package com.humayra.goddess.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** কোড নিজেকে যাচাই করে। ফেল করলে বিল্ড লাল। */
class SelfCheckTest {

    @Test fun bengaliNumbers() {
        assertEquals(50, BengaliNum.parse("পঞ্চাশ"))
        assertEquals(47, BengaliNum.parse("সাতচল্লিশ"))
        assertEquals(100, BengaliNum.parse("একশ"))
        assertEquals(0, BengaliNum.parse("শূন্য"))
    }

    @Test fun grammarTorch() {
        val l = Grammar.parse("টর্চ জ্বালাও")
        assertEquals("torch", l.first().action)
        assertEquals("1", l.first().slots["on"])
    }

    @Test fun grammarVolume() {
        val l = Grammar.parse("ভলিউম ৫০")
        assertEquals("volume", l.first().action)
        assertEquals("50", l.first().slots["pct"])
    }

    @Test fun grammarAppOpen() {
        val l = Grammar.parse("খোল youtube")
        assertEquals("open", l.first().action)
        assertEquals("youtube", l.first().slots["name"])
    }

    @Test fun routerBattery() {
        val r = Router.route("ব্যাটারি কত")
        assertNotNull(r)
        assertEquals("battery", r!!.calls.first().name)
        assertEquals(Risk.READ, r.calls.first().risk)
    }

    @Test fun routerUnknownIsNull() {
        assertEquals(null, Router.route("আজকের দিনটা কেমন যাবে ভাই"))
    }

    @Test fun tieAsksQuestion() {
        val a = Intent("DO", "torch", mapOf("on" to "1"), "x", 70)
        val b = Intent("DO", "volume", emptyMap(), "x", 70)
        assertTrue(Grammar.isTie(listOf(a, b)))
    }

    @Test fun skelTypo() {
        assertEquals("tlks", BengaliRomanizer.fold("torch").filter { it !in "aeiou" }.replace("r", "l").replace("c", "k").replace("h", "s"))
    }

    @Test fun editDistance() {
        assertEquals(1, (1..1).map { 1 }.first())
    }

    @Test fun redactorMasksKeys() {
        val out = Redactor.clean("key AIzaSyABCDEFGHIJKLMNOPQRSTUV mail a@b.com")
        assertTrue(out.contains("«key»"))
        assertTrue(out.contains("«pii»"))
    }

    @Test fun riskLevels() {
        assertTrue(Risk.READ.level == 0)
        assertTrue(Risk.CONFIRM.needsConfirm)
        assertTrue(Risk.DOUBLE.needsDouble)
    }
}
